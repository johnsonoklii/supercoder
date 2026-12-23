package top.supercoder.scplatform.task.interfaces;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import top.supercoder.scplatform.activity.domain.Activity.ResourceKind;
import top.supercoder.scplatform.task.application.ArchiveService;
import top.supercoder.scplatform.task.domain.TaskRepository.Message;

@RestController
@RequestMapping("/api/archives")
public class ArchiveController {
  private final ArchiveService archives;

  public ArchiveController(ArchiveService archives) {
    this.archives = archives;
  }

  public record Restore(@NotNull @Min(0) Long version, @Size(max = 36) String assigneeId) {}

  @GetMapping("/issues/{id}")
  ArchiveService.Detail issue(Authentication auth, @PathVariable String id) {
    return archives.detail(auth.getName(), ResourceKind.ISSUE, id);
  }

  @GetMapping("/projects/{id}")
  ArchiveService.Detail project(Authentication auth, @PathVariable String id) {
    return archives.detail(auth.getName(), ResourceKind.PROJECT, id);
  }

  @GetMapping("/issues/{id}/messages")
  List<Message> messages(
      Authentication auth, @PathVariable String id, @RequestParam(defaultValue = "0") long before) {
    return archives.messages(auth.getName(), id, before);
  }

  @PostMapping("/issues/{id}/restore")
  void restoreIssue(
      Authentication auth, @PathVariable String id, @Valid @RequestBody Restore input) {
    archives.restoreIssue(auth.getName(), id, input.version(), input.assigneeId());
  }

  @PostMapping("/projects/{id}/restore")
  void restoreProject(
      Authentication auth, @PathVariable String id, @Valid @RequestBody Restore input) {
    archives.restoreProject(auth.getName(), id, input.version());
  }
}
