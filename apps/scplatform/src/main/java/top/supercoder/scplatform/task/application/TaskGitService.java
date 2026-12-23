package top.supercoder.scplatform.task.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.supercoder.scplatform.git.application.GitBranchService;

@Service
public class TaskGitService {
  private final TaskAccessService access;
  private final GitBranchService branches;

  public TaskGitService(TaskAccessService access, GitBranchService branches) {
    this.access = access;
    this.branches = branches;
  }

  public GitBranchService.View get(String userId, String issueId) {
    var permissions = access.permissions(userId, issueId);
    return branches.get(issueId, permissions.issue().branch());
  }

  @Transactional
  public GitBranchService.View retry(String userId, String issueId) {
    var permissions = access.lock(userId, issueId);
    branches.retry(userId, issueId);
    return branches.get(issueId, permissions.issue().branch());
  }

  public GitBranchService.View confirm(String userId, String issueId) {
    var permissions = access.permissions(userId, issueId);
    branches.confirm(userId, permissions.issue().projectId(), issueId);
    return get(userId, issueId);
  }
}
