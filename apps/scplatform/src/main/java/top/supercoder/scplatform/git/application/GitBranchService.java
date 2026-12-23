package top.supercoder.scplatform.git.application;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import top.supercoder.scplatform.activity.application.ActivityService;
import top.supercoder.scplatform.activity.domain.Activity.ResourceKind;
import top.supercoder.scplatform.collaboration.application.AccessService;
import top.supercoder.scplatform.collaboration.domain.Collaboration.Project;
import top.supercoder.scplatform.git.domain.*;
import top.supercoder.scplatform.git.domain.GitBranch.State;
import top.supercoder.scplatform.shared.domain.BusinessException;

@Service
public class GitBranchService {
  private final GitRepository repository;
  private final GitProvider provider;
  private final GitSecrets secrets;
  private final AccessService access;
  private final ActivityService activities;
  private final TransactionTemplate transaction;

  public GitBranchService(
      GitRepository repository,
      GitProvider provider,
      GitSecrets secrets,
      AccessService access,
      ActivityService activities,
      PlatformTransactionManager transactions) {
    this.repository = repository;
    this.provider = provider;
    this.secrets = secrets;
    this.access = access;
    this.activities = activities;
    this.transaction = new TransactionTemplate(transactions);
  }

  public record Plan(String branch, GitConnection connection) {}

  public record View(
      String state,
      String branch,
      String repositoryUrl,
      String branchUrl,
      String baseBranch,
      String baseSha,
      String error) {}

  public Plan plan(Project project, long number, String requested, Boolean enabled) {
    String branch = requested == null ? "" : requested.trim();
    if (branch.isEmpty()) branch = "issue/" + project.projectKey() + "-" + number;
    branch = GitNames.branch(branch);
    Optional<GitConnection> connection =
        repository.connection(project.id()).filter(GitConnection::connected);
    boolean create =
        enabled != null ? enabled : connection.map(GitConnection::autoCreate).orElse(false);
    if (!create) return new Plan(branch, null);
    GitConnection linked =
        connection.orElseThrow(() -> BusinessException.invalid("请先在项目设置中绑定 GitHub 仓库和 Token"));
    if (branch.equals(project.defaultBranch())) throw BusinessException.invalid("开发分支不能与项目基线分支同名");
    if (repository.branchReserved(linked.repositoryId(), branch))
      throw BusinessException.conflict("该分支已被其他任务使用，请更换分支名称");
    return new Plan(branch, linked);
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public void enqueue(String userId, String issueId, Project project, Plan plan) {
    if (plan.connection() == null) return;
    GitConnection connection = plan.connection();
    repository.createBranch(
        new GitBranch(
            issueId,
            project.id(),
            connection.repositoryId(),
            connection.fullName(),
            plan.branch(),
            project.defaultBranch(),
            null,
            State.PENDING,
            null,
            false,
            null,
            0,
            userId,
            Instant.now().toString()));
  }

  public void requireEditable(String issueId, String requested) {
    repository
        .branch(issueId)
        .ifPresent(
            branch -> {
              if (!branch.branch().equals(requested == null ? "" : requested.trim()))
                throw BusinessException.conflict("该任务已关联远程分支，不能通过编辑任务更改分支名称");
            });
  }

  public View get(String issueId, String plannedBranch) {
    return repository
        .branch(issueId)
        .map(
            branch ->
                new View(
                    branch.state().name(),
                    branch.branch(),
                    "https://github.com/" + branch.fullName(),
                    "https://github.com/"
                        + branch.fullName()
                        + "/tree/"
                        + branchPath(branch.branch()),
                    branch.baseBranch(),
                    branch.baseSha(),
                    branch.error()))
        .orElseGet(() -> new View("UNMANAGED", plannedBranch, null, null, null, null, null));
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public void retry(String userId, String issueId) {
    GitBranch branch = repository.branch(issueId).orElseThrow(BusinessException::missing);
    repository
        .connection(branch.projectId())
        .filter(GitConnection::connected)
        .orElseThrow(() -> BusinessException.invalid("请先由项目管理员重新绑定 GitHub Token"));
    if (!repository.retry(issueId, userId)) throw BusinessException.conflict("当前分支状态不能重试，请刷新后查看");
    activities.record(
        userId, ResourceKind.ISSUE, issueId, "GIT_BRANCH_RETRY", null, "重试创建开发分支", List.of());
  }

  public void confirm(String userId, String projectId, String issueId) {
    access.projectAdmin(projectId, userId);
    GitBranch branch = repository.branch(issueId).orElseThrow(BusinessException::missing);
    if (branch.state() != State.NEEDS_CONFIRMATION) throw BusinessException.conflict("分支当前无需确认");
    GitConnection connection = usableConnection(branch);
    String sha;
    try {
      sha =
          provider
              .branchSha(branch.fullName(), branch.branch(), token(connection))
              .orElseThrow(() -> BusinessException.conflict("远程分支不存在，请核对 GitHub 仓库"));
    } catch (GitProviderException exception) {
      throw BusinessException.invalid(exception.getMessage());
    }
    if (!sha.equals(branch.baseSha())) throw BusinessException.conflict("远程分支已有其他提交，请先人工核对，不能直接关联");
    transaction.executeWithoutResult(
        status -> {
          access.lockProject(projectId, userId);
          access.projectAdmin(projectId, userId);
          if (!repository.canExecute(issueId, userId)) throw BusinessException.forbidden();
          if (!repository.confirm(issueId)) throw BusinessException.conflict("分支状态已变化，请刷新后重试");
          activities.record(
              userId,
              ResourceKind.ISSUE,
              issueId,
              "GIT_BRANCH_CONFIRMED",
              null,
              "管理员核对并关联远程分支：" + branch.branch(),
              List.of());
        });
  }

  public List<String> pending() {
    return repository.pending(System.currentTimeMillis());
  }

  public void process(String issueId) {
    String attemptId = UUID.randomUUID().toString();
    long now = System.currentTimeMillis();
    if (!repository.claim(issueId, attemptId, now, now + 120_000)) return;
    GitBranch branch = repository.branch(issueId).orElseThrow();
    boolean attempted = branch.creationAttempted();
    boolean writing = false;
    try {
      if (!repository.canExecute(issueId, branch.createdBy()))
        throw BusinessException.invalid("任务已归档或执行申请人已失去任务权限，请由当前任务成员处理");
      GitConnection connection = usableConnection(branch);
      String token = token(connection);
      String baseSha = branch.baseSha();
      if (baseSha == null) {
        baseSha =
            provider
                .branchSha(branch.fullName(), branch.baseBranch(), token)
                .orElseThrow(() -> BusinessException.invalid("基线分支不存在，请检查项目仓库设置"));
        if (!repository.setBase(issueId, attemptId, baseSha)) return;
      }
      Optional<String> existing = provider.branchSha(branch.fullName(), branch.branch(), token);
      if (existing.isPresent()) {
        if (attempted)
          finish(
              branch,
              attemptId,
              State.NEEDS_CONFIRMATION,
              "此前创建结果未确认，发现同名远程分支；请项目管理员核对后确认关联，不会自动复用或覆盖",
              true);
        else finish(branch, attemptId, State.FAILED, "GitHub 已有同名分支，未创建也未关联；请核对或移走冲突分支后重试", false);
        return;
      }
      boolean allowed =
          Boolean.TRUE.equals(
              transaction.execute(
                  status -> {
                    access.lockProject(branch.projectId(), branch.createdBy());
                    GitConnection current = usableConnection(branch);
                    if (current.version() != connection.version()
                        || !repository.canExecute(issueId, branch.createdBy()))
                      throw BusinessException.conflict("仓库授权或任务权限已变化，请重试");
                    return repository.markAttempted(issueId, attemptId);
                  }));
      if (!allowed) return;
      attempted = true;
      writing = true;
      provider.createBranch(branch.fullName(), branch.branch(), baseSha, token);
      finish(branch, attemptId, State.READY, null, true);
    } catch (GitProviderException exception) {
      finish(
          branch,
          attemptId,
          State.FAILED,
          exception.getMessage(),
          attempted && (!writing || exception.uncertain()));
    } catch (BusinessException exception) {
      finish(branch, attemptId, State.FAILED, exception.getMessage(), attempted);
    } catch (RuntimeException exception) {
      finish(branch, attemptId, State.FAILED, "分支创建暂未完成，请重试核查远程状态", attempted);
    }
  }

  private void finish(
      GitBranch branch, String attemptId, State state, String error, boolean attempted) {
    transaction.executeWithoutResult(
        status -> {
          if (!repository.finish(branch.issueId(), attemptId, state, error, attempted)) return;
          activities.record(
              branch.createdBy(),
              ResourceKind.ISSUE,
              branch.issueId(),
              state == State.READY ? "GIT_BRANCH_CREATED" : "GIT_BRANCH_FAILED",
              null,
              state == State.READY ? "创建开发分支：" + branch.branch() : error,
              List.of());
        });
  }

  private GitConnection usableConnection(GitBranch branch) {
    return repository
        .connection(branch.projectId())
        .filter(GitConnection::connected)
        .filter(connection -> connection.repositoryId().equals(branch.repositoryId()))
        .orElseThrow(() -> BusinessException.invalid("仓库授权已断开或变更，请由项目管理员重新绑定 Token"));
  }

  private String token(GitConnection connection) {
    return secrets.decrypt(connection.encryptedToken(), connection.projectId());
  }

  private String branchPath(String branch) {
    return java.net.URLEncoder.encode(branch, java.nio.charset.StandardCharsets.UTF_8)
        .replace("+", "%20")
        .replace("%2F", "/");
  }
}
