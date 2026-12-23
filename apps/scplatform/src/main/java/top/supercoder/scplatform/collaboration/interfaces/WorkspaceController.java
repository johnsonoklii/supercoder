package top.supercoder.scplatform.collaboration.interfaces;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import top.supercoder.scplatform.collaboration.application.*;
import top.supercoder.scplatform.collaboration.domain.Collaboration.Role;

@RestController
@RequestMapping("/api/workspaces")
public class WorkspaceController {
  private final WorkspaceService workspaces;
  private final ProjectService projects;
  private final InvitationService invitations;

  public WorkspaceController(
      WorkspaceService workspaces, ProjectService projects, InvitationService invitations) {
    this.workspaces = workspaces;
    this.projects = projects;
    this.invitations = invitations;
  }

  public record Name(@NotBlank @Size(max = 100) String name) {}

  public record ChangeRole(@NotNull Role role) {}

  public record Invite(@NotBlank @Email @Size(max = 254) String email) {}

  @GetMapping
  Object list(Authentication auth) {
    return workspaces.list(auth.getName());
  }

  @PostMapping
  Object create(Authentication auth, @Valid @RequestBody Name input) {
    return workspaces.create(auth.getName(), input.name());
  }

  @PatchMapping("/{id}")
  Object rename(Authentication auth, @PathVariable String id, @Valid @RequestBody Name input) {
    return workspaces.rename(auth.getName(), id, input.name());
  }

  @GetMapping("/{id}/members")
  Object members(Authentication auth, @PathVariable String id) {
    return workspaces.members(auth.getName(), id);
  }

  @PatchMapping("/{id}/members/{memberId}")
  void role(
      Authentication auth,
      @PathVariable String id,
      @PathVariable String memberId,
      @Valid @RequestBody ChangeRole input) {
    workspaces.changeRole(auth.getName(), id, memberId, input.role());
  }

  @DeleteMapping("/{id}/members/{memberId}")
  void remove(Authentication auth, @PathVariable String id, @PathVariable String memberId) {
    workspaces.removeMember(auth.getName(), id, memberId);
  }

  @GetMapping("/{id}/projects")
  Object projects(Authentication auth, @PathVariable String id) {
    return projects.list(auth.getName(), id);
  }

  @PostMapping("/{id}/projects")
  Object createProject(
      Authentication auth,
      @PathVariable String id,
      @Valid @RequestBody ProjectService.Input input) {
    return projects.create(auth.getName(), id, input);
  }

  @GetMapping("/{id}/invitations")
  Object invitations(Authentication auth, @PathVariable String id) {
    return invitations.list(auth.getName(), id);
  }

  @PostMapping("/{id}/invitations")
  Object invite(Authentication auth, @PathVariable String id, @Valid @RequestBody Invite input) {
    return invitations.create(auth.getName(), id, input.email());
  }

  @DeleteMapping("/{id}/invitations/{invitationId}")
  void revoke(Authentication auth, @PathVariable String id, @PathVariable String invitationId) {
    invitations.revoke(auth.getName(), id, invitationId);
  }
}
