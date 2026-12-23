package top.supercoder.scplatform.collaboration.interfaces;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import top.supercoder.scplatform.collaboration.application.ProjectService;
import top.supercoder.scplatform.collaboration.domain.Collaboration.Role;
import top.supercoder.scplatform.collaboration.interfaces.WorkspaceController.ChangeRole;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {
  private final ProjectService projects;

  public ProjectController(ProjectService projects) {
    this.projects = projects;
  }

  public record AddMember(@NotBlank String userId, @NotNull Role role) {}

  @GetMapping("/{id}")
  Object get(Authentication auth, @PathVariable String id) {
    return projects.get(auth.getName(), id);
  }

  @PatchMapping("/{id}")
  Object update(
      Authentication auth,
      @PathVariable String id,
      @Valid @RequestBody ProjectService.Input input) {
    return projects.update(auth.getName(), id, input);
  }

  @DeleteMapping("/{id}")
  void archive(
      Authentication auth, @PathVariable String id, @RequestParam(required = false) String reason) {
    projects.archive(auth.getName(), id, reason);
  }

  @GetMapping("/{id}/members")
  Object members(Authentication auth, @PathVariable String id) {
    return projects.members(auth.getName(), id);
  }

  @PostMapping("/{id}/members")
  void addMember(
      Authentication auth, @PathVariable String id, @Valid @RequestBody AddMember input) {
    projects.addMember(auth.getName(), id, input.userId(), input.role());
  }

  @PatchMapping("/{id}/members/{memberId}")
  void role(
      Authentication auth,
      @PathVariable String id,
      @PathVariable String memberId,
      @Valid @RequestBody ChangeRole input) {
    projects.changeRole(auth.getName(), id, memberId, input.role());
  }

  @DeleteMapping("/{id}/members/{memberId}")
  void remove(Authentication auth, @PathVariable String id, @PathVariable String memberId) {
    projects.removeMember(auth.getName(), id, memberId);
  }
}
