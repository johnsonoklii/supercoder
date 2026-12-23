package top.supercoder.scplatform.activity.domain;

import java.util.List;

public record Activity(
    long id,
    String workspaceId,
    String projectId,
    String issueId,
    String actorId,
    String actorName,
    String action,
    String subjectId,
    String subjectName,
    String detail,
    List<Change> changes,
    String createdAt) {
  public record Change(String field, String before, String after) {}

  public enum ResourceKind {
    WORKSPACE,
    PROJECT,
    ISSUE
  }

  public record Resource(
      String workspaceId,
      String projectId,
      String issueId,
      String title,
      String projectName,
      String workspaceName,
      String parentId,
      boolean archived,
      boolean projectArchived,
      boolean readable,
      boolean admin,
      long version,
      String archivedBy,
      String archivedAt,
      String archiveReason,
      String archivedByName) {}
}
