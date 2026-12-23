package top.supercoder.scplatform.activity.interfaces;

import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import top.supercoder.scplatform.activity.application.ActivityService;
import top.supercoder.scplatform.activity.domain.Activity;
import top.supercoder.scplatform.activity.domain.Activity.Resource;
import top.supercoder.scplatform.activity.domain.Activity.ResourceKind;

@RestController
@RequestMapping("/api")
public class ActivityController {
  private final ActivityService activities;

  public ActivityController(ActivityService activities) {
    this.activities = activities;
  }

  @GetMapping("/issues/{id}/activities")
  List<Activity> issue(
      Authentication auth, @PathVariable String id, @RequestParam(defaultValue = "0") long before) {
    return activities.list(auth.getName(), ResourceKind.ISSUE, id, before);
  }

  @GetMapping("/projects/{id}/activities")
  List<Activity> project(
      Authentication auth, @PathVariable String id, @RequestParam(defaultValue = "0") long before) {
    return activities.list(auth.getName(), ResourceKind.PROJECT, id, before);
  }

  @GetMapping("/workspaces/{id}/activities")
  List<Activity> workspace(
      Authentication auth, @PathVariable String id, @RequestParam(defaultValue = "0") long before) {
    return activities.list(auth.getName(), ResourceKind.WORKSPACE, id, before);
  }

  @GetMapping("/projects/{id}/archived-issues")
  List<Resource> issues(
      Authentication auth, @PathVariable String id, @RequestParam(defaultValue = "0") long offset) {
    return activities.archives(auth.getName(), ResourceKind.ISSUE, id, offset);
  }

  @GetMapping("/workspaces/{id}/archived-projects")
  List<Resource> projects(
      Authentication auth, @PathVariable String id, @RequestParam(defaultValue = "0") long offset) {
    return activities.archives(auth.getName(), ResourceKind.PROJECT, id, offset);
  }
}
