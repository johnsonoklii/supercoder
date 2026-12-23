package top.supercoder.scplatform.git.application;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import top.supercoder.scplatform.activity.application.ActivityService;
import top.supercoder.scplatform.activity.domain.Activity.ResourceKind;
import top.supercoder.scplatform.collaboration.application.AccessService;
import top.supercoder.scplatform.collaboration.domain.Collaboration.Project;
import top.supercoder.scplatform.collaboration.domain.CollaborationRepository;
import top.supercoder.scplatform.git.domain.*;
import top.supercoder.scplatform.shared.domain.BusinessException;

@Service
public class GitConnectionService {
  private final GitRepository repository;
  private final GitProvider provider;
  private final GitSecrets secrets;
  private final AccessService access;
  private final CollaborationRepository collaboration;
  private final ActivityService activities;
  private final TransactionTemplate transaction;

  public GitConnectionService(
      GitRepository repository,
      GitProvider provider,
      GitSecrets secrets,
      AccessService access,
      CollaborationRepository collaboration,
      ActivityService activities,
      PlatformTransactionManager transactions) {
    this.repository = repository;
    this.provider = provider;
    this.secrets = secrets;
    this.access = access;
    this.collaboration = collaboration;
    this.activities = activities;
    this.transaction = new TransactionTemplate(transactions);
  }

  public record Input(
      @NotBlank @Size(max = 500) String repositoryUrl,
      @NotBlank @Size(max = 100) String defaultBranch,
      @Size(max = 2000) String token,
      boolean autoCreate,
      @Min(0) long version) {}

  public record View(
      boolean connected,
      String repositoryUrl,
      String fullName,
      String defaultBranch,
      boolean autoCreate,
      long version) {}

  public View get(String userId, String projectId) {
    Project project = access.project(projectId, userId);
    return view(project, repository.connection(projectId));
  }

  public View connect(String userId, String projectId, Input input) {
    access.projectAdmin(projectId, userId);
    String fullName = GitNames.repository(input.repositoryUrl());
    String baseBranch = GitNames.branch(input.defaultBranch());
    Optional<GitConnection> previous = repository.connection(projectId);
    String token = input.token() == null ? "" : input.token().trim();
    if (token.isEmpty()) {
      GitConnection existing =
          previous
              .filter(GitConnection::connected)
              .filter(connection -> connection.fullName().equalsIgnoreCase(fullName))
              .orElseThrow(() -> BusinessException.invalid("首次绑定或更换仓库时，请提供 GitHub Token"));
      token = secrets.decrypt(existing.encryptedToken(), projectId);
    }
    if (token.chars().anyMatch(character -> character <= 32 || character >= 127))
      throw BusinessException.invalid("GitHub Token 不能包含空格或换行");
    String encrypted = secrets.encrypt(token, projectId);
    GitProvider.RepositoryInfo remote;
    try {
      remote = provider.inspect(fullName, token);
      if (provider.branchSha(remote.fullName(), baseBranch, token).isEmpty())
        throw BusinessException.invalid("基线分支不存在，请先在 GitHub 创建或选择有效分支");
    } catch (GitProviderException exception) {
      throw BusinessException.invalid(exception.getMessage());
    }
    return transaction.execute(
        status -> {
          Project project = access.lockProject(projectId, userId);
          access.projectAdmin(projectId, userId);
          Optional<GitConnection> current = repository.connection(projectId);
          if (current.map(GitConnection::version).orElse(0L) != input.version())
            throw BusinessException.conflict("仓库配置已被其他管理员修改，请刷新后重试");
          if (repository.hasBranches(projectId)
              && current.isPresent()
              && !current.get().repositoryId().equals(remote.id()))
            throw BusinessException.conflict("该项目已有任务分支，不能更换仓库；请为其他仓库创建新项目");
          GitConnection connection =
              new GitConnection(
                  projectId,
                  remote.id(),
                  remote.fullName(),
                  encrypted,
                  input.autoCreate(),
                  input.version() + 1,
                  userId,
                  Instant.now().toString());
          repository.saveConnection(connection);
          Project updated =
              new Project(
                  project.id(),
                  project.workspaceId(),
                  project.name(),
                  project.projectKey(),
                  project.description(),
                  connection.repositoryUrl(),
                  baseBranch,
                  project.issueCounter(),
                  project.archived(),
                  project.createdAt(),
                  project.role(),
                  project.taskCount());
          collaboration.updateProject(updated);
          activities.record(
              userId,
              ResourceKind.PROJECT,
              projectId,
              "GIT_CONNECTED",
              null,
              "验证并保存 GitHub 仓库授权：" + remote.fullName(),
              List.of());
          return view(updated, Optional.of(connection));
        });
  }

  public void disconnect(String userId, String projectId, long version) {
    transaction.executeWithoutResult(
        status -> {
          access.lockProject(projectId, userId);
          access.projectAdmin(projectId, userId);
          GitConnection current =
              repository.connection(projectId).orElseThrow(BusinessException::missing);
          if (current.version() != version) throw BusinessException.conflict("仓库配置已变化，请刷新后重试");
          repository.saveConnection(
              new GitConnection(
                  projectId,
                  current.repositoryId(),
                  current.fullName(),
                  null,
                  false,
                  version + 1,
                  userId,
                  Instant.now().toString()));
          activities.record(
              userId,
              ResourceKind.PROJECT,
              projectId,
              "GIT_DISCONNECTED",
              null,
              "移除 GitHub Token 并关闭自动创建分支；保留远程分支",
              List.of());
        });
  }

  private View view(Project project, Optional<GitConnection> connection) {
    return connection
        .map(
            value ->
                new View(
                    value.connected(),
                    value.repositoryUrl(),
                    value.fullName(),
                    project.defaultBranch(),
                    value.autoCreate(),
                    value.version()))
        .orElseGet(
            () -> new View(false, project.repositoryUrl(), "", project.defaultBranch(), false, 0));
  }
}
