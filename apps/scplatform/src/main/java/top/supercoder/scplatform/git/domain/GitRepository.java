package top.supercoder.scplatform.git.domain;

import java.util.List;
import java.util.Optional;
import top.supercoder.scplatform.git.domain.GitBranch.State;

public interface GitRepository {
  Optional<GitConnection> connection(String projectId);

  void saveConnection(GitConnection connection);

  boolean hasBranches(String projectId);

  Optional<GitBranch> branch(String issueId);

  void createBranch(GitBranch branch);

  boolean branchReserved(String repositoryId, String name);

  List<String> pending(long now);

  boolean claim(String issueId, String attemptId, long now, long leaseUntil);

  boolean setBase(String issueId, String attemptId, String sha);

  boolean markAttempted(String issueId, String attemptId);

  boolean finish(String issueId, String attemptId, State state, String error, boolean attempted);

  boolean retry(String issueId, String userId);

  boolean confirm(String issueId);

  boolean canExecute(String issueId, String userId);
}
