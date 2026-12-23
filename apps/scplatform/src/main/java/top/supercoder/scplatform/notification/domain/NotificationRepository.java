package top.supercoder.scplatform.notification.domain;

import java.util.List;

public interface NotificationRepository {
  record View(
      long id,
      String kind,
      String readAt,
      String createdAt,
      String actorName,
      String title,
      String excerpt,
      String workspaceId,
      String workspaceName,
      String projectId,
      String projectName,
      String issueId,
      Long messageId,
      boolean accessible,
      boolean archived) {}

  record UnreadTask(String issueId, long lastMessageId, long unreadCount) {}

  List<View> list(String userId, long before, boolean unread, String kind, int limit);

  long unreadCount(String userId);

  long latestId(String userId);

  void markRead(String userId, long id, String timestamp);

  void markAllRead(String userId, long upTo, String timestamp);

  void notifyActivity(
      long activityId, String actorId, List<String> recipients, String kind, String timestamp);

  void notifyMention(long messageId, String actorId, List<String> recipients, String timestamp);

  List<String> mentions(long messageId);

  void addMention(long messageId, String userId);

  void lockUser(String userId);

  boolean messageBelongs(String issueId, long messageId);

  void advanceRead(String userId, String issueId, long messageId);

  List<UnreadTask> unreadTasks(String userId, String projectId);
}
