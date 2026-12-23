package top.supercoder.scplatform.task.application;

import org.springframework.stereotype.Service;
import top.supercoder.scplatform.collaboration.application.AccessService;
import top.supercoder.scplatform.collaboration.domain.Collaboration.Role;
import top.supercoder.scplatform.shared.domain.BusinessException;
import top.supercoder.scplatform.task.domain.Issue;
import top.supercoder.scplatform.task.domain.TaskPermissions;
import top.supercoder.scplatform.task.domain.TaskRepository;

@Service
public class TaskAccessService {
  private final TaskRepository tasks;
  private final AccessService access;

  public TaskAccessService(TaskRepository tasks, AccessService access) {
    this.tasks = tasks;
    this.access = access;
  }

  public TaskPermissions permissions(String userId, String id) {
    Issue issue = tasks.find(id).orElseThrow(BusinessException::missing);
    var project = access.project(issue.projectId(), userId);
    Issue root =
        issue.parentId() == null
            ? issue
            : tasks.find(issue.parentId()).orElseThrow(BusinessException::missing);
    TaskPermissions permissions =
        new TaskPermissions(
            issue, root, userId, project.role() == Role.ADMIN, tasks.isMember(root.id(), userId));
    permissions.requireRead();
    return permissions;
  }

  public TaskPermissions lock(String userId, String id) {
    Issue issue = tasks.find(id).orElseThrow(BusinessException::missing);
    access.lockProject(issue.projectId(), userId);
    return permissions(userId, id);
  }
}
