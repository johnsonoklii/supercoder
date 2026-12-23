package top.supercoder.scplatform.task.application;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.supercoder.scplatform.activity.application.ActivityService;
import top.supercoder.scplatform.activity.domain.Activity.ResourceKind;
import top.supercoder.scplatform.activity.domain.Changes;
import top.supercoder.scplatform.collaboration.application.AccessService;
import top.supercoder.scplatform.collaboration.domain.Collaboration.Role;
import top.supercoder.scplatform.collaboration.domain.CollaborationRepository;
import top.supercoder.scplatform.git.application.GitBranchService;
import top.supercoder.scplatform.notification.application.NotificationService;
import top.supercoder.scplatform.shared.domain.*;
import top.supercoder.scplatform.task.domain.*;
import top.supercoder.scplatform.task.domain.Issue.Status;

@Service
@Transactional(readOnly = true)
public class TaskService {
  private final TaskRepository tasks;
  private final AccessService access;
  private final TaskAccessService taskAccess;
  private final ActivityService activities;
  private final NotificationService notifications;
  private final CollaborationRepository collaboration;
  private final GitBranchService gitBranches;

  public TaskService(
      TaskRepository tasks,
      AccessService access,
      TaskAccessService taskAccess,
      ActivityService activities,
      NotificationService notifications,
      CollaborationRepository collaboration,
      GitBranchService gitBranches) {
    this.tasks = tasks;
    this.access = access;
    this.taskAccess = taskAccess;
    this.activities = activities;
    this.notifications = notifications;
    this.collaboration = collaboration;
    this.gitBranches = gitBranches;
  }

  public record Input(
      @NotBlank @Size(max = 200) String title,
      @Size(max = 20000) String description,
      @Size(max = 10000) String acceptance,
      @NotNull Status status,
      String assigneeId,
      @Size(max = 200) String branch,
      String parentId,
      @Min(0) Long version,
      Boolean createBranch,
      Issue.Kind kind) {
    public Input(
        String title,
        String description,
        String acceptance,
        Status status,
        String assigneeId,
        String branch,
        String parentId,
        Long version,
        Boolean createBranch) {
      this(
          title,
          description,
          acceptance,
          status,
          assigneeId,
          branch,
          parentId,
          version,
          createBranch,
          null);
    }

    public Input(
        String title,
        String description,
        String acceptance,
        Status status,
        String assigneeId,
        String branch,
        String parentId,
        Long version) {
      this(
          title,
          description,
          acceptance,
          status,
          assigneeId,
          branch,
          parentId,
          version,
          null,
          null);
    }
  }

  public List<Issue> list(String userId, String projectId, TaskRepository.Scope scope) {
    boolean admin = access.project(projectId, userId).role() == Role.ADMIN;
    TaskRepository.Scope selected =
        scope == null
            ? (admin ? TaskRepository.Scope.ALL : TaskRepository.Scope.PARTICIPATING)
            : scope;
    if (selected == TaskRepository.Scope.ALL && !admin) throw BusinessException.forbidden();
    return tasks.visibleList(projectId, userId, admin, selected);
  }

  public Issue get(String userId, String id) {
    return taskAccess.permissions(userId, id).issue();
  }

  public Issue lock(String userId, String id) {
    return taskAccess.lock(userId, id).issue();
  }

  @Transactional
  public Issue create(String userId, String projectId, Input input) {
    var project = access.lockProject(projectId, userId);
    String parentId = Fields.optionalId(input.parentId());
    String assigneeId = Fields.optionalId(input.assigneeId());
    Issue.Kind kind = input.kind() == null ? Issue.Kind.DEVELOPMENT : input.kind();
    if (kind == Issue.Kind.COORDINATION && (parentId != null || input.status() == Status.DONE))
      throw BusinessException.invalid("协调任务必须是顶层任务，创建时不能已完成");
    if (parentId != null) {
      TaskPermissions parent = taskAccess.permissions(userId, parentId);
      parent.issue().requireValidParent(projectId);
      parent.issue().requireLegacyChildrenAllowed(tasks.hasOpenCoordinationLinks(parentId));
      if (assigneeId != null && !tasks.isMember(parent.root().id(), assigneeId))
        parent.requireManageMembers();
    }
    access.requireProjectMember(projectId, assigneeId);
    String timestamp = Instant.now().toString();
    long number = tasks.nextNumber(projectId);
    var branchPlan =
        kind == Issue.Kind.COORDINATION
            ? new GitBranchService.Plan("", null)
            : gitBranches.plan(project, number, input.branch(), input.createBranch());
    Issue issue =
        fromInput(
            UUID.randomUUID().toString(),
            projectId,
            number,
            parentId,
            userId,
            0,
            timestamp,
            timestamp,
            input,
            null,
            branchPlan.branch());
    tasks.create(issue);
    if (kind == Issue.Kind.COORDINATION)
      tasks.createCoordinationRoom(issue.id(), project.workspaceId());
    gitBranches.enqueue(userId, issue.id(), project, branchPlan);
    String rootId = parentId == null ? issue.id() : parentId;
    tasks.addMember(rootId, projectId, userId, timestamp);
    if (assigneeId != null) tasks.addMember(rootId, projectId, assigneeId, timestamp);
    long event =
        activities.record(
            userId, ResourceKind.ISSUE, issue.id(), "TASK_CREATED", assigneeId, "创建任务", List.of());
    if (assigneeId != null) notifications.activity(event, userId, List.of(assigneeId), "ASSIGNED");
    return issue;
  }

  @Transactional
  public Issue update(String userId, String id, Input input) {
    TaskPermissions permissions = taskAccess.lock(userId, id);
    Issue previous = permissions.issue();
    if (input.version() == null) throw BusinessException.invalid("任务版本不能为空");
    previous.requireVersion(input.version());
    if (input.kind() != null && input.kind() != previous.kind())
      throw BusinessException.conflict("任务类型创建后不可修改，请新建协调任务并关联开发任务");
    if (previous.kind() == Issue.Kind.COORDINATION) permissions.requireManageMembers();
    previous.requireCoordinationUpdate(
        input.status(),
        Fields.optionalId(input.assigneeId()),
        tasks.hasOpenCoordinationLinks(id),
        tasks.hasUnalignedCoordinationLinks(id));
    String branch =
        previous.kind() == Issue.Kind.COORDINATION
            ? ""
            : input.branch() == null || input.branch().isBlank()
                ? previous.branch()
                : input.branch().trim();
    gitBranches.requireEditable(id, branch);
    requireEditableParent(userId, previous);
    if (previous.status() != input.status())
      previous.requireDirectCompletionAllowed(input.status(), tasks.children(id));
    String assigneeId = Fields.optionalId(input.assigneeId());
    permissions.requireAssignmentChange(assigneeId);
    if (assigneeId != null && !tasks.isMember(permissions.root().id(), assigneeId))
      permissions.requireManageMembers();
    access.requireProjectMember(previous.projectId(), assigneeId);
    Issue next =
        fromInput(
            id,
            previous.projectId(),
            previous.number(),
            previous.parentId(),
            previous.createdBy(),
            previous.version() + 1,
            previous.createdAt(),
            Instant.now().toString(),
            input,
            previous,
            branch);
    tasks.update(next);
    if (assigneeId != null)
      tasks.addMember(permissions.root().id(), previous.projectId(), assigneeId, next.updatedAt());
    var changes =
        new Changes()
            .field("title", previous.title(), next.title())
            .field("description", previous.description(), next.description())
            .field("acceptance", previous.acceptance(), next.acceptance())
            .field("status", previous.status(), next.status())
            .field("assigneeId", previous.assigneeId(), next.assigneeId())
            .field("branch", previous.branch(), next.branch());
    if (!changes.values().isEmpty()) {
      long event =
          activities.record(
              userId, ResourceKind.ISSUE, id, "TASK_UPDATED", assigneeId, "更新任务", changes.values());
      Set<String> recipients = new LinkedHashSet<>();
      String kind = "TASK_UPDATED";
      if (!Objects.equals(previous.assigneeId(), assigneeId) && assigneeId != null) {
        recipients.add(assigneeId);
        kind = "ASSIGNED";
      }
      if (previous.status() != next.status()) {
        if (next.status() == Status.IN_REVIEW) {
          String reviewer = permissions.root().assigneeId();
          if (reviewer != null) recipients.add(reviewer);
          if (next.assigneeId() != null) recipients.add(next.assigneeId());
          String creator = permissions.root().createdBy();
          if (tasks.isMember(permissions.root().id(), creator)) recipients.add(creator);
          if (recipients.stream().noneMatch(recipient -> !recipient.equals(userId)))
            collaboration.projectMembers(next.projectId()).stream()
                .filter(member -> member.role() == Role.ADMIN && !member.id().equals(userId))
                .map(member -> member.id())
                .sorted()
                .findFirst()
                .ifPresent(recipients::add);
          kind = "REVIEW_REQUESTED";
        } else if (previous.status() == Status.IN_REVIEW || next.status() == Status.DONE) {
          recipients.addAll(
              tasks.members(permissions.root().id()).stream()
                  .map(TaskRepository.TaskMember::id)
                  .toList());
          kind = "REVIEW_RESULT";
        }
      }
      notifications.activity(event, userId, recipients, kind);
    }
    return next;
  }

  @Transactional
  public Issue accept(String userId, String id, long version, String note) {
    Issue issue = lock(userId, id);
    issue.requireVersion(version);
    if (!userId.equals(issue.assigneeId())) access.projectAdmin(issue.projectId(), userId);
    issue.requireAcceptable(tasks.children(id), tasks.incompleteChildren(id));
    tasks.accept(id, userId, Fields.text(note, "验收说明", 2000, true), Instant.now().toString());
    long event =
        activities.record(userId, ResourceKind.ISSUE, id, "TASK_ACCEPTED", null, note, List.of());
    notifications.activity(
        event,
        userId,
        tasks.members(id).stream().map(TaskRepository.TaskMember::id).toList(),
        "REVIEW_RESULT");
    return get(userId, id);
  }

  @Transactional
  public void archive(String userId, String id, long version, String reason) {
    Issue issue = lock(userId, id);
    issue.requireVersion(version);
    issue.requireCoordinationArchiveAllowed(tasks.hasOpenCoordinationLinks(id));
    requireEditableParent(userId, issue);
    if (!userId.equals(issue.createdBy())) access.projectAdmin(issue.projectId(), userId);
    if (tasks.children(id) > 0) throw BusinessException.conflict("请先归档子任务");
    if (issue.parentId() != null && issue.status() != Status.DONE) {
      taskAccess.permissions(userId, id).requireManageMembers();
      if (reason == null || reason.isBlank()) throw BusinessException.invalid("归档未完成子任务请填写原因");
    }
    String explanation = Fields.text(reason, "归档原因", 2000, false);
    String timestamp = Instant.now().toString();
    tasks.archive(id, timestamp);
    tasks.archiveDetails(id, userId, explanation, timestamp);
    long event =
        activities.record(
            userId, ResourceKind.ISSUE, id, "TASK_ARCHIVED", null, explanation, List.of());
    if (issue.parentId() != null)
      activities.record(
          userId,
          ResourceKind.ISSUE,
          issue.parentId(),
          "CHILD_ARCHIVED",
          null,
          "归档子任务 #" + issue.number() + "「" + issue.title() + "」：" + explanation,
          List.of());
    String root = issue.parentId() == null ? id : issue.parentId();
    notifications.activity(
        event,
        userId,
        tasks.members(root).stream().map(TaskRepository.TaskMember::id).toList(),
        "TASK_ARCHIVED");
  }

  private void requireEditableParent(String userId, Issue issue) {
    if (issue.parentId() != null) get(userId, issue.parentId()).requireOpenParent();
  }

  private Issue fromInput(
      String id,
      String projectId,
      long number,
      String parentId,
      String creatorId,
      long version,
      String createdAt,
      String updatedAt,
      Input input,
      Issue previous,
      String branch) {
    return new Issue(
        id,
        projectId,
        number,
        parentId,
        Fields.text(input.title(), "任务标题", 200, true),
        Fields.text(input.description(), "任务描述", 20000, false),
        Fields.text(input.acceptance(), "验收标准", 10000, false),
        input.status(),
        Fields.optionalId(input.assigneeId()),
        Fields.text(branch, "开发分支", 200, false),
        creatorId,
        previous != null && input.status() == Status.DONE ? previous.acceptedBy() : null,
        previous != null && input.status() == Status.DONE ? previous.acceptanceNote() : null,
        previous != null && input.status() == Status.DONE ? previous.acceptedAt() : null,
        false,
        version,
        createdAt,
        updatedAt,
        previous != null
            ? previous.kind()
            : input.kind() == null ? Issue.Kind.DEVELOPMENT : input.kind());
  }
}
