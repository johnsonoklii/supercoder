package top.supercoder.scplatform.task.application;

import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.supercoder.scplatform.activity.application.ActivityService;
import top.supercoder.scplatform.activity.domain.Activity.ResourceKind;
import top.supercoder.scplatform.collaboration.application.AccessService;
import top.supercoder.scplatform.notification.application.NotificationService;
import top.supercoder.scplatform.shared.domain.BusinessException;
import top.supercoder.scplatform.task.domain.TaskPermissions;
import top.supercoder.scplatform.task.domain.TaskRepository;
import top.supercoder.scplatform.task.domain.TaskRepository.TaskMember;

@Service
@Transactional(readOnly = true)
public class TaskMembershipService {
  private final TaskRepository tasks;
  private final TaskAccessService taskAccess;
  private final AccessService access;
  private final ActivityService activities;
  private final NotificationService notifications;

  public TaskMembershipService(
      TaskRepository tasks,
      TaskAccessService taskAccess,
      AccessService access,
      ActivityService activities,
      NotificationService notifications) {
    this.tasks = tasks;
    this.taskAccess = taskAccess;
    this.access = access;
    this.activities = activities;
    this.notifications = notifications;
  }

  public record Membership(
      String rootIssueId,
      boolean canManage,
      boolean canAssign,
      List<TaskMember> members,
      boolean coordinationLocked) {}

  public Membership get(String userId, String id) {
    TaskPermissions permissions = taskAccess.permissions(userId, id);
    boolean coordinationLocked = tasks.hasOpenCoordinationLinks(id);
    return new Membership(
        permissions.root().id(),
        permissions.canManageMembers(),
        permissions.canAssign() && !coordinationLocked,
        tasks.members(permissions.root().id()),
        coordinationLocked);
  }

  @Transactional
  public void add(String userId, String id, String memberId) {
    TaskPermissions permissions = taskAccess.lock(userId, id);
    permissions.requireManageMembers();
    access.requireProjectMember(permissions.issue().projectId(), memberId);
    if (tasks.isMember(permissions.root().id(), memberId)) return;
    tasks.addMember(
        permissions.root().id(),
        permissions.issue().projectId(),
        memberId,
        Instant.now().toString());
    long event =
        activities.record(
            userId,
            ResourceKind.ISSUE,
            permissions.root().id(),
            "TASK_MEMBER_ADDED",
            memberId,
            "添加任务成员",
            List.of());
    notifications.activity(event, userId, List.of(memberId), "MEMBER_ADDED");
  }

  @Transactional
  public void remove(String userId, String id, String memberId) {
    TaskPermissions permissions = taskAccess.lock(userId, id);
    permissions.requireManageMembers();
    if (tasks.hasFamilyAssignment(permissions.root().id(), memberId))
      throw BusinessException.conflict("请先转交该成员在父任务及子任务中的负责人职责");
    if (!tasks.isMember(permissions.root().id(), memberId)) return;
    tasks.removeMember(permissions.root().id(), memberId);
    activities.record(
        userId,
        ResourceKind.ISSUE,
        permissions.root().id(),
        "TASK_MEMBER_REMOVED",
        memberId,
        "移除任务成员",
        List.of());
  }
}
