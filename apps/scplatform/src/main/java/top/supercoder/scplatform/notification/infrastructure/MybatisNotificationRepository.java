package top.supercoder.scplatform.notification.infrastructure;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import java.util.List;
import org.springframework.stereotype.Repository;
import top.supercoder.scplatform.notification.domain.NotificationRepository;
import top.supercoder.scplatform.notification.infrastructure.data.NotificationDO;
import top.supercoder.scplatform.notification.infrastructure.mapper.NotificationMapper;

@Repository
public class MybatisNotificationRepository implements NotificationRepository {
  private final NotificationMapper mapper;

  public MybatisNotificationRepository(NotificationMapper mapper) {
    this.mapper = mapper;
  }

  public List<View> list(String userId, long before, boolean unread, String kind, int limit) {
    return mapper.views(userId, before, unread, kind, limit);
  }

  public long unreadCount(String userId) {
    return mapper.selectCount(
        Wrappers.<NotificationDO>lambdaQuery()
            .eq(NotificationDO::getRecipientId, userId)
            .isNull(NotificationDO::getReadAt));
  }

  public long latestId(String userId) {
    return mapper.latestId(userId);
  }

  public void markRead(String userId, long id, String timestamp) {
    mapper.update(
        Wrappers.<NotificationDO>lambdaUpdate()
            .eq(NotificationDO::getRecipientId, userId)
            .eq(NotificationDO::getId, id)
            .isNull(NotificationDO::getReadAt)
            .set(NotificationDO::getReadAt, timestamp));
  }

  public void markAllRead(String userId, long upTo, String timestamp) {
    mapper.update(
        Wrappers.<NotificationDO>lambdaUpdate()
            .eq(NotificationDO::getRecipientId, userId)
            .le(NotificationDO::getId, upTo)
            .isNull(NotificationDO::getReadAt)
            .set(NotificationDO::getReadAt, timestamp));
  }

  public void notifyActivity(
      long activityId, String actorId, List<String> recipients, String kind, String timestamp) {
    recipients.stream()
        .distinct()
        .filter(user -> !user.equals(actorId))
        .forEach(
            user ->
                mapper.insert(
                    new NotificationDO(null, user, activityId, null, kind, timestamp, null)));
  }

  public void notifyMention(
      long messageId, String actorId, List<String> recipients, String timestamp) {
    recipients.stream()
        .distinct()
        .filter(user -> !user.equals(actorId))
        .forEach(
            user ->
                mapper.insert(
                    new NotificationDO(null, user, null, messageId, "MENTION", timestamp, null)));
  }

  public List<String> mentions(long messageId) {
    return mapper.mentions(messageId);
  }

  public void addMention(long messageId, String userId) {
    mapper.addMention(messageId, userId);
  }

  public void lockUser(String userId) {
    mapper.lockUser(userId);
  }

  public boolean messageBelongs(String issueId, long messageId) {
    return mapper.messageBelongs(issueId, messageId) > 0;
  }

  public void advanceRead(String userId, String issueId, long messageId) {
    if (mapper.advanceRead(userId, issueId, messageId) == 0)
      mapper.insertRead(userId, issueId, messageId);
  }

  public List<UnreadTask> unreadTasks(String userId, String projectId) {
    return mapper.unreadTasks(userId, projectId);
  }
}
