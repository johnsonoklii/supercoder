package top.supercoder.scplatform.collaboration.application;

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
public class WorkspaceService {
  private final CollaborationRepository repository;
  private final AccessService access;
  private final ActivityService activities;

  public WorkspaceService(
      CollaborationRepository repository, AccessService access, ActivityService activities) {
    this.repository = repository;
    this.access = access;
    this.activities = activities;
  }

  public List<Workspace> list(String userId) {
    return repository.workspaces(userId);
  }

  @Transactional
  public Workspace create(String userId, String name) {
    Workspace workspace =
        new Workspace(
            UUID.randomUUID().toString(),
            Fields.text(name, "工作空间名称", 100, true),
            userId,
            Instant.now().toString(),
            Role.ADMIN);
    repository.createWorkspace(workspace);
    activities.record(
        userId,
        ResourceKind.WORKSPACE,
        workspace.id(),
        "WORKSPACE_CREATED",
        null,
        "创建工作空间",
        List.of());
    return workspace;
  }

  @Transactional
  public Workspace rename(String userId, String id, String name) {
    Workspace previous = access.lockWorkspace(id, userId);
    access.workspaceAdmin(id, userId);
    repository.renameWorkspace(id, Fields.text(name, "工作空间名称", 100, true));
    var changes = new Changes().field("name", previous.name(), name.trim());
    if (!changes.values().isEmpty())
      activities.record(
          userId,
          ResourceKind.WORKSPACE,
          id,
          "WORKSPACE_UPDATED",
          null,
          "更新空间名称",
          changes.values());
    return access.workspace(id, userId);
  }

  public List<Member> members(String userId, String id) {
    access.workspace(id, userId);
    return repository.workspaceMembers(id);
  }

  @Transactional
  public void changeRole(String userId, String id, String memberId, Role role) {
    access.lockWorkspace(id, userId);
    access.workspaceAdmin(id, userId);
    requireAdminRemains(repository.workspaceMembers(id), memberId, role);
    Role previous =
        repository.workspaceMembers(id).stream()
            .filter(member -> member.id().equals(memberId))
            .findFirst()
            .orElseThrow(BusinessException::missing)
            .role();
    repository.saveWorkspaceMember(id, memberId, Objects.requireNonNull(role));
    if (previous != role)
      activities.record(
          userId,
          ResourceKind.WORKSPACE,
          id,
          "WORKSPACE_ROLE_CHANGED",
          memberId,
          "修改空间角色",
          new Changes().field("role", previous, role).values());
  }

  @Transactional
  public void removeMember(String userId, String id, String memberId) {
    access.lockWorkspace(id, userId);
    access.workspaceAdmin(id, userId);
    requireAdminRemains(repository.workspaceMembers(id), memberId, null);
    if (repository.hasActiveWorkspaceAssignments(id, memberId))
      throw BusinessException.conflict("请先转交该成员负责的未完成任务");
    if (repository.isSoleProjectAdmin(id, memberId))
      throw BusinessException.conflict("请先为该成员管理的项目设置其他管理员");
    repository.removeWorkspaceMember(id, memberId);
    activities.record(
        userId,
        ResourceKind.WORKSPACE,
        id,
        "WORKSPACE_MEMBER_REMOVED",
        memberId,
        "移除空间成员",
        List.of());
  }

  static void requireAdminRemains(List<Member> members, String memberId, Role role) {
    Member previous =
        members.stream()
            .filter(member -> member.id().equals(memberId))
            .findFirst()
            .orElseThrow(BusinessException::missing);
    long administrators = members.stream().filter(member -> member.role() == Role.ADMIN).count();
    Collaboration.requireAnotherAdmin(previous.role(), role, administrators);
  }
}
