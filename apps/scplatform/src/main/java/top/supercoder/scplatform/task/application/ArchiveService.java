package top.supercoder.scplatform.task.application;

import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.supercoder.scplatform.activity.application.ActivityService;
import top.supercoder.scplatform.activity.domain.Activity.*;
import top.supercoder.scplatform.collaboration.application.AccessService;
import top.supercoder.scplatform.collaboration.domain.CollaborationRepository;
import top.supercoder.scplatform.notification.application.NotificationService;
import top.supercoder.scplatform.shared.domain.*;
import top.supercoder.scplatform.task.domain.*;
import top.supercoder.scplatform.task.domain.Issue.Status;

@Service
@Transactional(readOnly = true)
public class ArchiveService {
  private final TaskRepository tasks;
  private final CollaborationRepository collaboration;
  private final AccessService access;
  private final ActivityService activities;
  private final NotificationService notifications;

  public ArchiveService(
      TaskRepository tasks,
      CollaborationRepository collaboration,
      AccessService access,
      ActivityService activities,
      NotificationService notifications) {
    this.tasks = tasks;
    this.collaboration = collaboration;
    this.access = access;
    this.activities = activities;
    this.notifications = notifications;
  }

  public record Detail(Resource resource, Issue issue) {}

  public Detail detail(String userId, ResourceKind kind, String id) {
    Resource resource = activities.requireAdmin(userId, kind, id);
    if (!resource.archived() && !resource.projectArchived())
      throw BusinessException.conflict("资源未归档");
    return new Detail(
        resource,
        kind == ResourceKind.ISSUE
            ? tasks.findIncludingArchived(id).orElseThrow(BusinessException::missing)
            : null);
  }

  public List<TaskRepository.Message> messages(String userId, String id, long before) {
    detail(userId, ResourceKind.ISSUE, id);
    return tasks.messages(id, Math.max(0, before), 0, 50);
  }

  @Transactional
  public void restoreIssue(String userId, String id, long version, String requestedAssignee) {
    Resource initial = activities.requireAdmin(userId, ResourceKind.ISSUE, id);
    access.lockProject(initial.projectId(), userId);
    activities.requireAdmin(userId, ResourceKind.ISSUE, id);
    Issue issue = tasks.findIncludingArchived(id).orElseThrow(BusinessException::missing);
    issue.requireVersion(version);
    Issue parent =
        issue.parentId() == null
            ? null
            : tasks.findIncludingArchived(issue.parentId()).orElseThrow(BusinessException::missing);
    issue.requireRestorable(parent);
    String assignee = Fields.optionalId(requestedAssignee);
    if (assignee == null) assignee = issue.assigneeId();
    String selectedAssignee = assignee;
    boolean currentMember =
        selectedAssignee != null
            && collaboration.projectMembers(issue.projectId()).stream()
                .anyMatch(member -> member.id().equals(selectedAssignee));
    if (assignee != null && (issue.status() != Status.DONE || requestedAssignee != null))
      access.requireProjectMember(issue.projectId(), assignee);
    if (issue.status() != Status.DONE && assignee == null)
      throw BusinessException.invalid("恢复活跃任务时请指定负责人");
    String timestamp = Instant.now().toString();
    tasks.restore(id, assignee, timestamp);
    String root = issue.parentId() == null ? id : issue.parentId();
    if (assignee != null && currentMember)
      tasks.addMember(root, issue.projectId(), assignee, timestamp);
    long event =
        activities.record(userId, ResourceKind.ISSUE, id, "TASK_RESTORED", null, "恢复任务", List.of());
    if (parent != null)
      activities.record(
          userId,
          ResourceKind.ISSUE,
          parent.id(),
          "CHILD_RESTORED",
          null,
          "恢复子任务 #" + issue.number() + "「" + issue.title() + "」",
          List.of());
    notifications.activity(
        event,
        userId,
        tasks.members(root).stream().map(TaskRepository.TaskMember::id).toList(),
        "TASK_RESTORED");
  }

  @Transactional
  public void restoreProject(String userId, String id, long version) {
    Resource initial = activities.requireAdmin(userId, ResourceKind.PROJECT, id);
    access.lockWorkspace(initial.workspaceId(), userId);
    collaboration.lockProject(id);
    Resource resource = activities.requireAdmin(userId, ResourceKind.PROJECT, id);
    if (resource.version() != version) throw BusinessException.conflict("项目归档状态已变化，请刷新");
    if (!resource.archived()) throw BusinessException.conflict("项目已经恢复");
    collaboration.changeArchive(id, false, userId, "", Instant.now().toString());
    activities.record(
        userId, ResourceKind.PROJECT, id, "PROJECT_RESTORED", null, "恢复项目", List.of());
  }
}
