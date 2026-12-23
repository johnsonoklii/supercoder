package top.supercoder.scplatform.git.infrastructure;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import top.supercoder.scplatform.git.domain.*;
import top.supercoder.scplatform.git.domain.GitBranch.State;
import top.supercoder.scplatform.git.infrastructure.data.*;
import top.supercoder.scplatform.git.infrastructure.mapper.*;

@Repository
public class MybatisGitRepository implements GitRepository {
  private final GitConnectionMapper connections;
  private final GitBranchMapper branches;

  public MybatisGitRepository(GitConnectionMapper connections, GitBranchMapper branches) {
    this.connections = connections;
    this.branches = branches;
  }

  public Optional<GitConnection> connection(String projectId) {
    return Optional.ofNullable(connections.selectById(projectId))
        .map(
            row ->
                new GitConnection(
                    row.getProjectId(),
                    row.getRepositoryId(),
                    row.getFullName(),
                    row.getEncryptedToken(),
                    row.getAutoCreate(),
                    row.getVersion(),
                    row.getUpdatedBy(),
                    row.getUpdatedAt()));
  }

  public void saveConnection(GitConnection connection) {
    var row =
        new GitConnectionDO(
            connection.projectId(),
            connection.repositoryId(),
            connection.fullName(),
            connection.encryptedToken(),
            connection.autoCreate(),
            connection.version(),
            connection.updatedBy(),
            connection.updatedAt());
    if (connections.selectById(connection.projectId()) == null) connections.insert(row);
    else connections.updateById(row);
  }

  public boolean hasBranches(String projectId) {
    return branches.selectCount(
            new LambdaQueryWrapper<GitBranchDO>().eq(GitBranchDO::getProjectId, projectId))
        > 0;
  }

  public Optional<GitBranch> branch(String issueId) {
    return Optional.ofNullable(branches.selectById(issueId))
        .map(
            row ->
                new GitBranch(
                    row.getIssueId(),
                    row.getProjectId(),
                    row.getRepositoryId(),
                    row.getFullName(),
                    row.getBranch(),
                    row.getBaseBranch(),
                    row.getBaseSha(),
                    State.valueOf(row.getState()),
                    row.getError(),
                    row.getCreationAttempted(),
                    row.getAttemptId(),
                    row.getLeaseUntil(),
                    row.getCreatedBy(),
                    row.getUpdatedAt()));
  }

  public void createBranch(GitBranch branch) {
    branches.insert(
        new GitBranchDO(
            branch.issueId(),
            branch.projectId(),
            branch.repositoryId(),
            branch.fullName(),
            branch.branch(),
            branch.baseBranch(),
            branch.baseSha(),
            branch.state().name(),
            branch.error(),
            branch.creationAttempted(),
            branch.attemptId(),
            branch.leaseUntil(),
            branch.createdBy(),
            branch.updatedAt()));
  }

  public boolean branchReserved(String repositoryId, String name) {
    return branches.selectCount(
            new LambdaQueryWrapper<GitBranchDO>()
                .eq(GitBranchDO::getRepositoryId, repositoryId)
                .eq(GitBranchDO::getBranch, name))
        > 0;
  }

  public List<String> pending(long now) {
    return branches.pending(now);
  }

  public boolean claim(String issueId, String attemptId, long now, long leaseUntil) {
    return branches.claim(issueId, attemptId, now, leaseUntil, Instant.now().toString()) == 1;
  }

  private LambdaUpdateWrapper<GitBranchDO> attempt(String issueId, String attemptId) {
    return new LambdaUpdateWrapper<GitBranchDO>()
        .eq(GitBranchDO::getIssueId, issueId)
        .eq(GitBranchDO::getAttemptId, attemptId)
        .eq(GitBranchDO::getState, State.CREATING.name());
  }

  public boolean setBase(String issueId, String attemptId, String sha) {
    return branches.update(null, attempt(issueId, attemptId).set(GitBranchDO::getBaseSha, sha))
        == 1;
  }

  public boolean markAttempted(String issueId, String attemptId) {
    return branches.update(
            null, attempt(issueId, attemptId).set(GitBranchDO::getCreationAttempted, true))
        == 1;
  }

  public boolean finish(
      String issueId, String attemptId, State state, String error, boolean attempted) {
    return branches.update(
            null,
            attempt(issueId, attemptId)
                .set(GitBranchDO::getState, state.name())
                .set(GitBranchDO::getError, error)
                .set(GitBranchDO::getCreationAttempted, attempted)
                .set(GitBranchDO::getLeaseUntil, 0)
                .set(GitBranchDO::getUpdatedAt, Instant.now().toString()))
        == 1;
  }

  public boolean retry(String issueId, String userId) {
    return branches.update(
            null,
            new LambdaUpdateWrapper<GitBranchDO>()
                .eq(GitBranchDO::getIssueId, issueId)
                .eq(GitBranchDO::getState, State.FAILED.name())
                .set(GitBranchDO::getState, State.PENDING.name())
                .set(GitBranchDO::getError, null)
                .set(GitBranchDO::getAttemptId, null)
                .set(GitBranchDO::getCreatedBy, userId)
                .set(GitBranchDO::getUpdatedAt, Instant.now().toString()))
        == 1;
  }

  public boolean confirm(String issueId) {
    return branches.update(
            null,
            new LambdaUpdateWrapper<GitBranchDO>()
                .eq(GitBranchDO::getIssueId, issueId)
                .eq(GitBranchDO::getState, State.NEEDS_CONFIRMATION.name())
                .set(GitBranchDO::getState, State.READY.name())
                .set(GitBranchDO::getError, null)
                .set(GitBranchDO::getUpdatedAt, Instant.now().toString()))
        == 1;
  }

  public boolean canExecute(String issueId, String userId) {
    return branches.countExecutable(issueId, userId) == 1;
  }
}
