package top.supercoder.scplatform.git.interfaces;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import top.supercoder.scplatform.git.application.GitConnectionService;

@RestController
@RequestMapping("/api/projects/{id}/git")
public class ProjectGitController {
  private final GitConnectionService connections;

  public ProjectGitController(GitConnectionService connections) {
    this.connections = connections;
  }

  public record Disconnect(@NotNull @Min(0) Long version) {}

  @GetMapping
  GitConnectionService.View get(Authentication auth, @PathVariable String id) {
    return connections.get(auth.getName(), id);
  }

  @PutMapping
  GitConnectionService.View connect(
      Authentication auth,
      @PathVariable String id,
      @Valid @RequestBody GitConnectionService.Input input) {
    return connections.connect(auth.getName(), id, input);
  }

  @PostMapping("/disconnect")
  void disconnect(
      Authentication auth, @PathVariable String id, @Valid @RequestBody Disconnect input) {
    connections.disconnect(auth.getName(), id, input.version());
  }
}
