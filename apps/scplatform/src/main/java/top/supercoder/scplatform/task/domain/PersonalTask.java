package top.supercoder.scplatform.task.domain;

public record PersonalTask(
    String id,
    String projectId,
    String projectName,
    String projectKey,
    long number,
    String title,
    Issue.Status status,
    String assigneeId,
    String assigneeName,
    String parentId,
    Long parentNumber,
    String parentTitle,
    String updatedAt) {
  public enum View {
    ASSIGNED,
    PARTICIPATING
  }

  public enum Filter {
    ACTIVE,
    ALL,
    BACKLOG,
    READY,
    IN_PROGRESS,
    IN_REVIEW,
    DONE
  }

  public record Query(View view, Filter filter, String projectId, String search, int offset) {}
}
