package top.supercoder.scplatform.git.domain;

public record GitBranch(
    String issueId,
    String projectId,
    String repositoryId,
    String fullName,
    String branch,
    String baseBranch,
    String baseSha,
    State state,
    String error,
    boolean creationAttempted,
    String attemptId,
    long leaseUntil,
    String createdBy,
    String updatedAt) {
  public enum State {
    PENDING,
    CREATING,
    READY,
    FAILED,
    NEEDS_CONFIRMATION
  }
}
