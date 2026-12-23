package top.supercoder.scplatform.collaboration.interfaces;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import top.supercoder.scplatform.collaboration.application.InvitationService;

@RestController
@RequestMapping("/api/invitations")
public class InvitationController {
  private final InvitationService invitations;

  public InvitationController(InvitationService invitations) {
    this.invitations = invitations;
  }

  @GetMapping
  Object list(Authentication auth) {
    return invitations.pending(auth.getName());
  }

  @GetMapping("/preview/{token}")
  Object preview(Authentication auth, @PathVariable String token) {
    return invitations.preview(auth.getName(), token);
  }

  @PostMapping("/{id}/accept")
  Object accept(Authentication auth, @PathVariable String id) {
    return invitations.accept(auth.getName(), id);
  }
}
