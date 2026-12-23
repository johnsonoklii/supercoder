package top.supercoder.scplatform.task.interfaces;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import top.supercoder.scplatform.task.application.PersonalTaskService;
import top.supercoder.scplatform.task.domain.PersonalTask;

@RestController
@RequestMapping("/api/workspaces/{workspaceId}/my-tasks")
public class PersonalTaskController {
  private final PersonalTaskService tasks;

  public PersonalTaskController(PersonalTaskService tasks) {
    this.tasks = tasks;
  }

  @GetMapping
  PersonalTaskService.Page list(
      Authentication auth,
      @PathVariable String workspaceId,
      @RequestParam(defaultValue = "ASSIGNED") PersonalTask.View view,
      @RequestParam(defaultValue = "ALL") PersonalTask.Filter status,
      @RequestParam(required = false) String projectId,
      @RequestParam(defaultValue = "") String search,
      @RequestParam(defaultValue = "0") int offset) {
    return tasks.list(
        auth.getName(),
        workspaceId,
        new PersonalTask.Query(view, status, projectId, search, offset));
  }
}
