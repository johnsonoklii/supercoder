package top.supercoder.scplatform.notification.interfaces;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import top.supercoder.scplatform.notification.application.NotificationService;
import top.supercoder.scplatform.notification.domain.NotificationRepository.UnreadTask;
import top.supercoder.scplatform.notification.domain.NotificationRepository.View;

@RestController
@RequestMapping("/api")
public class NotificationController {
  private final NotificationService notifications;

  public NotificationController(NotificationService notifications) {
    this.notifications = notifications;
  }

  public record ReadAll(@NotNull @Min(0) Long upTo) {}

  public record ReadPosition(@NotNull @Min(1) Long messageId) {}

  @GetMapping("/notifications")
  List<View> list(
      Authentication auth,
      @RequestParam(defaultValue = "0") long before,
      @RequestParam(defaultValue = "false") boolean unread,
      @RequestParam(required = false) String kind) {
    return notifications.list(auth.getName(), before, unread, kind);
  }

  @GetMapping("/notifications/count")
  NotificationService.Count count(Authentication auth) {
    return notifications.count(auth.getName());
  }

  @PostMapping("/notifications/{id}/read")
  void read(Authentication auth, @PathVariable long id) {
    notifications.read(auth.getName(), id);
  }

  @PostMapping("/notifications/read-all")
  void readAll(Authentication auth, @Valid @RequestBody ReadAll input) {
    notifications.readAll(auth.getName(), input.upTo());
  }

  @PostMapping("/issues/{id}/read-position")
  void readTask(
      Authentication auth, @PathVariable String id, @Valid @RequestBody ReadPosition input) {
    notifications.readTask(auth.getName(), id, input.messageId());
  }

  @GetMapping("/projects/{id}/unread-tasks")
  List<UnreadTask> tasks(Authentication auth, @PathVariable String id) {
    return notifications.unreadTasks(auth.getName(), id);
  }
}
