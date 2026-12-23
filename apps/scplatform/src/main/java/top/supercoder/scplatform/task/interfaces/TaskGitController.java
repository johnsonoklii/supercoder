package top.supercoder.scplatform.task.interfaces;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import top.supercoder.scplatform.git.application.GitBranchService;
import top.supercoder.scplatform.task.application.TaskGitService;

@RestController
@RequestMapping("/api/issues/{id}/git-branch")
public class TaskGitController {
  private final TaskGitService git;

  public TaskGitController(TaskGitService git) {
    this.git = git;
  }

  @GetMapping
  GitBranchService.View get(Authentication auth, @PathVariable String id) {
    return git.get(auth.getName(), id);
  }

  @PostMapping("/retry")
  GitBranchService.View retry(Authentication auth, @PathVariable String id) {
    return git.retry(auth.getName(), id);
  }

  @PostMapping("/confirm")
  GitBranchService.View confirm(Authentication auth, @PathVariable String id) {
    return git.confirm(auth.getName(), id);
  }
}
