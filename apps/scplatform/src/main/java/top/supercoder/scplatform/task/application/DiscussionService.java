package top.supercoder.scplatform.task.application;

import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.supercoder.scplatform.notification.application.NotificationService;
import top.supercoder.scplatform.shared.domain.*;
import top.supercoder.scplatform.task.domain.TaskRepository;
import top.supercoder.scplatform.task.domain.TaskRepository.Message;

@Service
public class DiscussionService {
  private final TaskRepository repository;
  private final TaskService tasks;
  private final NotificationService notifications;

  public DiscussionService(
      TaskRepository repository, TaskService tasks, NotificationService notifications) {
    this.repository = repository;
    this.tasks = tasks;
    this.notifications = notifications;
  }

  @Transactional(readOnly = true)
  public List<Message> list(String userId, String issueId, long before, long after, int limit) {
    tasks.get(userId, issueId);
    return repository.messages(issueId, before, after, Math.clamp(limit, 1, 100));
  }

  @Transactional
  public Message send(
      String userId, String issueId, String body, String clientId, List<String> mentionedUserIds) {
    tasks.lock(userId, issueId);
    try {
      UUID.fromString(clientId);
    } catch (Exception error) {
      throw BusinessException.invalid("消息标识无效");
    }
    String content = Fields.text(body, "消息", 10000, true);
    List<String> mentioned = notifications.validateMentions(issueId, mentionedUserIds);
    Optional<Message> previous = repository.message(issueId, clientId);
    if (previous.isPresent()) {
      Message message = previous.orElseThrow();
      if (!userId.equals(message.authorId())
          || !content.equals(message.body())
          || !mentioned.equals(notifications.mentions(message.id())))
        throw BusinessException.conflict("消息标识已使用");
      return message;
    }
    repository.send(issueId, userId, clientId, content, Instant.now().toString());
    Message message = repository.message(issueId, clientId).orElseThrow();
    notifications.mention(message.id(), userId, mentioned);
    return message;
  }

  public record MessageWindow(
      Message target, List<Message> before, List<Message> after, List<String> mentionedUserIds) {}

  @Transactional(readOnly = true)
  public MessageWindow around(String userId, String issueId, long messageId) {
    tasks.get(userId, issueId);
    Message message =
        repository.messageById(issueId, messageId).orElseThrow(BusinessException::missing);
    return new MessageWindow(
        message,
        repository.messages(issueId, messageId, 0, 20),
        repository.messages(issueId, 0, messageId, 20),
        notifications.mentions(messageId));
  }
}
