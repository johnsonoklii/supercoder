package top.supercoder.scplatform.notification.application;

import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import top.supercoder.scplatform.activity.application.ActivityService;
import top.supercoder.scplatform.activity.domain.Activity.ResourceKind;
import top.supercoder.scplatform.notification.domain.NotificationRepository;
import top.supercoder.scplatform.notification.domain.NotificationRepository.*;
import top.supercoder.scplatform.shared.domain.BusinessException;

@Service
@Transactional(readOnly = true)
public class NotificationService {
  private final NotificationRepository repository;
  private final ActivityService access;

  public NotificationService(NotificationRepository repository, ActivityService access) {
    this.repository = repository;
    this.access = access;
  }

  public List<View> list(String userId, long before, boolean unread, String kind) {
    return repository.list(userId, Math.max(0, before), unread, kind, 50);
  }

  public record Count(long unread, long latestId) {}

  public Count count(String userId) {
    long latestId = repository.latestId(userId);
    return new Count(repository.unreadCount(userId), latestId);
  }

  @Transactional
  public void read(String userId, long id) {
    repository.markRead(userId, id, Instant.now().toString());
  }

  @Transactional
  public void readAll(String userId, long upTo) {
    repository.markAllRead(userId, upTo, Instant.now().toString());
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public void activity(long eventId, String actorId, Collection<String> recipients, String kind) {
    repository.notifyActivity(
        eventId,
        actorId,
        List.copyOf(new LinkedHashSet<>(recipients)),
        kind,
        Instant.now().toString());
  }

  public List<String> mentions(long messageId) {
    return repository.mentions(messageId);
  }

  public List<String> validateMentions(String issueId, List<String> mentioned) {
    List<String> ids =
        mentioned == null ? List.of() : mentioned.stream().distinct().sorted().toList();
    if (ids.size() > 30) throw BusinessException.invalid("一次最多提及 30 位成员");
    for (String id : ids) {
      var resource = access.requireRead(id, ResourceKind.ISSUE, issueId);
      if (resource.archived() || resource.projectArchived())
        throw BusinessException.invalid("不能提及已归档任务的成员");
    }
    return ids;
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public void mention(long messageId, String authorId, List<String> ids) {
    ids.forEach(id -> repository.addMention(messageId, id));
    repository.notifyMention(messageId, authorId, ids, Instant.now().toString());
  }

  @Transactional
  public void readTask(String userId, String issueId, long messageId) {
    var resource = access.requireRead(userId, ResourceKind.ISSUE, issueId);
    if (resource.archived() || resource.projectArchived())
      throw BusinessException.conflict("任务已归档");
    if (!repository.messageBelongs(issueId, messageId))
      throw BusinessException.invalid("阅读位置不属于此任务");
    repository.lockUser(userId);
    repository.advanceRead(userId, issueId, messageId);
  }

  public List<UnreadTask> unreadTasks(String userId, String projectId) {
    access.requireRead(userId, ResourceKind.PROJECT, projectId);
    return repository.unreadTasks(userId, projectId);
  }
}
