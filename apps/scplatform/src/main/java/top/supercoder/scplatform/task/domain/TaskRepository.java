package top.supercoder.scplatform.task.domain;

import java.util.*;

public interface TaskRepository {
  void createCoordinationRoom(String issueId, String workspaceId);

  boolean hasOpenCoordinationLinks(String issueId);

  boolean hasUnalignedCoordinationLinks(String issueId);

  enum Scope {
    ALL,
    PARTICIPATING,
    ASSIGNED
  }

  record TaskMember(String id, String email, String displayName) {}

  record Message(
      long id,
      String issueId,
      String authorId,
      String authorName,
      String clientMessageId,
      String body,
      String createdAt) {}

  Optional<Issue> find(String id);

  Optional<Issue> findIncludingArchived(String id);

  void archiveDetails(String id, String userId, String reason, String timestamp);

  void restore(String id, String assigneeId, String timestamp);

  Optional<Message> messageById(String issueId, long messageId);

  List<Issue> list(String projectId);

  List<Issue> visibleList(String projectId, String userId, boolean projectAdmin, Scope scope);

  List<PersonalTask> personalList(String workspaceId, String userId, PersonalTask.Query query);

  boolean isMember(String rootIssueId, String userId);

  List<TaskMember> members(String rootIssueId);

  void addMember(String rootIssueId, String projectId, String userId, String timestamp);

  void removeMember(String rootIssueId, String userId);

  boolean hasFamilyAssignment(String rootIssueId, String userId);

  long nextNumber(String projectId);

  void create(Issue issue);

  void update(Issue issue);

  void accept(String id, String userId, String note, String timestamp);

  void archive(String id, String timestamp);

  long children(String parentId);

  long incompleteChildren(String parentId);

  List<Message> messages(String issueId, long before, long after, int limit);

  Optional<Message> message(String issueId, String clientId);

  void send(String issueId, String authorId, String clientId, String body, String timestamp);
}
