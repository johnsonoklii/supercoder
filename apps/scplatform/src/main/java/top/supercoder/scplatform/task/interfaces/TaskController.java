package top.supercoder.scplatform.task.interfaces;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import top.supercoder.scplatform.task.application.*;
import top.supercoder.scplatform.task.domain.TaskRepository.Scope;

@RestController
@RequestMapping("/api")
public class TaskController {
  private final TaskService tasks;
  private final DiscussionService discussions;
  private final TaskMembershipService membership;

  public TaskController(
      TaskService tasks, DiscussionService discussions, TaskMembershipService membership) {
    this.tasks = tasks;
    this.discussions = discussions;
    this.membership = membership;
  }

  public record Accept(@NotNull @Min(0) Long version, @NotBlank @Size(max = 2000) String note) {}

  public record SendMessage(
      @NotBlank @Size(max = 10000) String body,
      @NotBlank String clientMessageId,
      @Size(max = 30) List<@NotBlank @Size(max = 36) String> mentionedUserIds) {}

  public record AddMember(@NotBlank @Size(max = 36) String userId) {}

  @GetMapping("/projects/{id}/issues")
  Object list(
      Authentication auth, @PathVariable String id, @RequestParam(required = false) Scope scope) {
    return tasks.list(auth.getName(), id, scope);
  }

  @GetMapping("/issues/{id}/members")
  Object members(Authentication auth, @PathVariable String id) {
    return membership.get(auth.getName(), id);
  }

  @PostMapping("/issues/{id}/members")
  void addMember(
      Authentication auth, @PathVariable String id, @Valid @RequestBody AddMember input) {
    membership.add(auth.getName(), id, input.userId());
  }

  @DeleteMapping("/issues/{id}/members/{userId}")
  void removeMember(Authentication auth, @PathVariable String id, @PathVariable String userId) {
    membership.remove(auth.getName(), id, userId);
  }

  @PostMapping("/projects/{id}/issues")
  Object create(
      Authentication auth, @PathVariable String id, @Valid @RequestBody TaskService.Input input) {
    return tasks.create(auth.getName(), id, input);
  }

  @GetMapping("/issues/{id}")
  Object get(Authentication auth, @PathVariable String id) {
    return tasks.get(auth.getName(), id);
  }

  @PatchMapping("/issues/{id}")
  Object update(
      Authentication auth, @PathVariable String id, @Valid @RequestBody TaskService.Input input) {
    return tasks.update(auth.getName(), id, input);
  }

  @PostMapping("/issues/{id}/accept")
  Object accept(Authentication auth, @PathVariable String id, @Valid @RequestBody Accept input) {
    return tasks.accept(auth.getName(), id, input.version(), input.note());
  }

  @DeleteMapping("/issues/{id}")
  void archive(
      Authentication auth,
      @PathVariable String id,
      @RequestParam long version,
      @RequestParam(required = false) String reason) {
    tasks.archive(auth.getName(), id, version, reason);
  }

  @GetMapping("/issues/{id}/messages")
  Object messages(
      Authentication auth,
      @PathVariable String id,
      @RequestParam(defaultValue = "0") long before,
      @RequestParam(defaultValue = "0") long after,
      @RequestParam(defaultValue = "50") int limit) {
    return discussions.list(auth.getName(), id, before, after, limit);
  }

  @PostMapping("/issues/{id}/messages")
  Object send(Authentication auth, @PathVariable String id, @Valid @RequestBody SendMessage input) {
    return discussions.send(
        auth.getName(), id, input.body(), input.clientMessageId(), input.mentionedUserIds());
  }

  @GetMapping("/issues/{id}/messages/{messageId}")
  Object around(Authentication auth, @PathVariable String id, @PathVariable long messageId) {
    return discussions.around(auth.getName(), id, messageId);
  }
}
