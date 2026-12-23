package top.supercoder.scplatform.collaboration.application;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.supercoder.scplatform.activity.application.ActivityService;
import top.supercoder.scplatform.activity.domain.Activity.ResourceKind;
import top.supercoder.scplatform.activity.domain.Changes;
import top.supercoder.scplatform.collaboration.domain.*;
import top.supercoder.scplatform.collaboration.domain.Collaboration.*;
import top.supercoder.scplatform.shared.domain.*;

@Service
@Transactional(readOnly = true)
public class ProjectService {
  private final CollaborationRepository repository;
  private final AccessService access;
  private final ActivityService activities;

  public ProjectService(
      CollaborationRepository repository, AccessService access, ActivityService activities) {
    this.repository = repository;
    this.access = access;
    this.activities = activities;
  }

  public record Input(
      @NotBlank @Size(max = 100) String name,
      @Size(max = 12) String projectKey,
      @Size(max = 5000) String description,
      @Size(max = 500) String repositoryUrl,
      @NotBlank @Size(max = 100) String defaultBranch) {}

  public List<Project> list(String userId, String workspaceId) {
    access.workspace(workspaceId, userId);
    return repository.projects(workspaceId, userId);
  }

  public Project get(String userId, String id) {
    return access.project(id, userId);
  }

  @Transactional
  public Project create(String userId, String workspaceId, Input input) {
    access.lockWorkspace(workspaceId, userId);
    String id = UUID.randomUUID().toString();
    Project project =
        new Project(
            id,
            workspaceId,
            Fields.text(input.name(), "项目名称", 100, true),
            Collaboration.projectKey(input.projectKey()),
            Fields.text(input.description(), "项目描述", 5000, false),
            Collaboration.repositoryUrl(input.repositoryUrl()),
            Fields.text(input.defaultBranch(), "默认分支", 100, true),
            0,
            false,
            Instant.now().toString(),
            Role.ADMIN,
            0);
    repository.createProject(project, userId);
    activities.record(userId, ResourceKind.PROJECT, id, "PROJECT_CREATED", null, "创建项目", List.of());
    return project;
  }

  @Transactional
  public Project update(String userId, String id, Input input) {
    Project previous = access.lockProject(id, userId);
    access.projectAdmin(id, userId);
    if (repository.hasGitConnection(id)
        && (!previous.repositoryUrl().equals(Collaboration.repositoryUrl(input.repositoryUrl()))
            || !previous.defaultBranch().equals(input.defaultBranch().trim())))
      throw BusinessException.conflict("已绑定的仓库地址和基线分支请在代码仓库授权区域修改");
    Project next =
        new Project(
            id,
            previous.workspaceId(),
            Fields.text(input.name(), "项目名称", 100, true),
            previous.projectKey(),
            Fields.text(input.description(), "项目描述", 5000, false),
            Collaboration.repositoryUrl(input.repositoryUrl()),
            Fields.text(input.defaultBranch(), "默认分支", 100, true),
            previous.issueCounter(),
            false,
            previous.createdAt(),
            previous.role(),
            previous.taskCount());
    repository.updateProject(next);
    var changes =
        new Changes()
            .field("name", previous.name(), next.name())
            .field("description", previous.description(), next.description())
            .field("repositoryUrl", previous.repositoryUrl(), next.repositoryUrl())
            .field("defaultBranch", previous.defaultBranch(), next.defaultBranch());
    if (!changes.values().isEmpty())
      activities.record(
          userId, ResourceKind.PROJECT, id, "PROJECT_UPDATED", null, "更新项目", changes.values());
    return next;
  }

  @Transactional
  public void archive(String userId, String id, String reason) {
    access.lockProject(id, userId);
    access.projectAdmin(id, userId);
    if (repository.hasActiveProjectTasks(id)) throw BusinessException.conflict("请先完成或归档项目中的任务");
    String explanation = Fields.text(reason, "归档原因", 2000, false);
    repository.changeArchive(id, true, userId, explanation, Instant.now().toString());
    activities.record(
        userId, ResourceKind.PROJECT, id, "PROJECT_ARCHIVED", null, explanation, List.of());
  }

  public List<Member> members(String userId, String id) {
    access.project(id, userId);
    return repository.projectMembers(id);
  }

  @Transactional
  public void addMember(String userId, String id, String memberId, Role role) {
    Project project = access.lockProject(id, userId);
    access.projectAdmin(id, userId);
    access.workspace(project.workspaceId(), memberId);
    if (repository.projectMembers(id).stream().anyMatch(member -> member.id().equals(memberId)))
      throw BusinessException.conflict("该成员已加入项目");
    repository.saveProjectMember(id, memberId, Objects.requireNonNull(role));
    activities.record(
        userId, ResourceKind.PROJECT, id, "PROJECT_MEMBER_ADDED", memberId, "添加项目成员", List.of());
  }

  @Transactional
  public void changeRole(String userId, String id, String memberId, Role role) {
    access.lockProject(id, userId);
    access.projectAdmin(id, userId);
    WorkspaceService.requireAdminRemains(repository.projectMembers(id), memberId, role);
    Role previous =
        repository.projectMembers(id).stream()
            .filter(member -> member.id().equals(memberId))
            .findFirst()
            .orElseThrow(BusinessException::missing)
            .role();
    repository.saveProjectMember(id, memberId, Objects.requireNonNull(role));
    if (previous != role)
      activities.record(
          userId,
          ResourceKind.PROJECT,
          id,
          "PROJECT_ROLE_CHANGED",
          memberId,
          "修改项目角色",
          new Changes().field("role", previous, role).values());
  }

  @Transactional
  public void removeMember(String userId, String id, String memberId) {
    access.lockProject(id, userId);
    access.projectAdmin(id, userId);
    WorkspaceService.requireAdminRemains(repository.projectMembers(id), memberId, null);
    if (repository.hasActiveProjectAssignments(id, memberId))
      throw BusinessException.conflict("请先转交该成员负责的未完成任务");
    repository.removeProjectMember(id, memberId);
    activities.record(
        userId, ResourceKind.PROJECT, id, "PROJECT_MEMBER_REMOVED", memberId, "移除项目成员", List.of());
  }
}
