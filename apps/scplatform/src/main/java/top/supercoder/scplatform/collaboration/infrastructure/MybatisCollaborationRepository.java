package top.supercoder.scplatform.collaboration.infrastructure;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import top.supercoder.scplatform.collaboration.domain.Collaboration.*;
import top.supercoder.scplatform.collaboration.domain.CollaborationRepository;
import top.supercoder.scplatform.collaboration.infrastructure.data.InvitationDO;
import top.supercoder.scplatform.collaboration.infrastructure.data.ProjectDO;
import top.supercoder.scplatform.collaboration.infrastructure.data.WorkspaceDO;
import top.supercoder.scplatform.collaboration.infrastructure.mapper.InvitationMapper;
import top.supercoder.scplatform.collaboration.infrastructure.mapper.ProjectMapper;
import top.supercoder.scplatform.collaboration.infrastructure.mapper.WorkspaceMapper;

@Repository
public class MybatisCollaborationRepository implements CollaborationRepository {
  public boolean hasGitConnection(String projectId) {
    return projects.countGitConnections(projectId) > 0;
  }

  private final WorkspaceMapper workspaces;
  private final ProjectMapper projects;
  private final InvitationMapper invitations;

  public MybatisCollaborationRepository(
      WorkspaceMapper workspaces, ProjectMapper projects, InvitationMapper invitations) {
    this.workspaces = workspaces;
    this.projects = projects;
    this.invitations = invitations;
  }

  public List<Workspace> workspaces(String userId) {
    return workspaces.findForUser(userId);
  }

  public Optional<Workspace> workspace(String id, String userId) {
    return Optional.ofNullable(workspaces.findForMember(id, userId));
  }

  public void createWorkspace(Workspace workspace) {
    workspaces.insert(
        new WorkspaceDO(
            workspace.id(), workspace.name(), workspace.createdBy(), workspace.createdAt()));
    saveWorkspaceMember(workspace.id(), workspace.createdBy(), Role.ADMIN);
  }

  public void renameWorkspace(String id, String name) {
    workspaces.update(
        Wrappers.<WorkspaceDO>lambdaUpdate()
            .eq(WorkspaceDO::getId, id)
            .set(WorkspaceDO::getName, name));
  }

  public void lockWorkspace(String id) {
    workspaces.lockById(id);
  }

  public List<Member> workspaceMembers(String id) {
    return workspaces.findMembers(id);
  }

  public void saveWorkspaceMember(String workspaceId, String userId, Role role) {
    if (workspaces.updateMemberRole(workspaceId, userId, role) == 0) {
      workspaces.insertMember(workspaceId, userId, role);
    }
  }

  public void removeWorkspaceMember(String workspaceId, String userId) {
    workspaces.deleteProjectMemberships(workspaceId, userId);
    workspaces.deleteMember(workspaceId, userId);
  }

  public boolean hasActiveWorkspaceAssignments(String workspaceId, String userId) {
    return workspaces.countActiveAssignments(workspaceId, userId) > 0;
  }

  public boolean isSoleProjectAdmin(String workspaceId, String userId) {
    return workspaces.countSoleProjectAdminRoles(workspaceId, userId) > 0;
  }

  public List<Project> projects(String workspaceId, String userId) {
    return projects.findForUser(workspaceId, userId);
  }

  public Optional<Project> project(String id, String userId) {
    return Optional.ofNullable(projects.findForMember(id, userId));
  }

  public Optional<Project> projectIncludingArchived(String id, String userId) {
    return Optional.ofNullable(projects.findIncludingArchived(id, userId));
  }

  public void changeArchive(
      String id, boolean archived, String actorId, String reason, String timestamp) {
    projects.changeArchive(id, archived, actorId, reason, timestamp);
  }

  public Optional<String> projectWorkspace(String id) {
    return Optional.ofNullable(projects.selectById(id)).map(ProjectDO::getWorkspaceId);
  }

  public void lockProject(String id) {
    projects.lockById(id);
  }

  public void createProject(Project project, String creatorId) {
    projects.insert(
        new ProjectDO(
            project.id(),
            project.workspaceId(),
            project.name(),
            project.projectKey(),
            project.description(),
            project.repositoryUrl(),
            project.defaultBranch(),
            project.issueCounter(),
            project.archived(),
            project.createdAt()));
    saveProjectMember(project.id(), creatorId, Role.ADMIN);
  }

  public void updateProject(Project project) {
    projects.update(
        Wrappers.<ProjectDO>lambdaUpdate()
            .eq(ProjectDO::getId, project.id())
            .set(ProjectDO::getName, project.name())
            .set(ProjectDO::getDescription, project.description())
            .set(ProjectDO::getRepositoryUrl, project.repositoryUrl())
            .set(ProjectDO::getDefaultBranch, project.defaultBranch()));
  }

  public void archiveProject(String id) {
    projects.update(
        Wrappers.<ProjectDO>lambdaUpdate()
            .eq(ProjectDO::getId, id)
            .set(ProjectDO::getArchived, true));
  }

  public boolean hasActiveProjectTasks(String id) {
    return projects.countActiveTasks(id) > 0;
  }

  public List<Member> projectMembers(String id) {
    return projects.findMembers(id);
  }

  public void saveProjectMember(String projectId, String userId, Role role) {
    if (projects.updateMemberRole(projectId, userId, role) == 0) {
      projects.insertMember(projectId, userId, role);
    }
  }

  public void removeProjectMember(String projectId, String userId) {
    projects.deleteMember(projectId, userId);
  }

  public boolean hasActiveProjectAssignments(String projectId, String userId) {
    return projects.countActiveAssignments(projectId, userId) > 0;
  }

  public void saveInvitation(Invitation invitation) {
    invitations.update(
        Wrappers.<InvitationDO>lambdaUpdate()
            .eq(InvitationDO::getWorkspaceId, invitation.workspaceId())
            .eq(InvitationDO::getEmail, invitation.email())
            .isNull(InvitationDO::getAcceptedAt)
            .set(InvitationDO::getRevoked, true));
    invitations.insert(
        new InvitationDO(
            invitation.id(),
            invitation.workspaceId(),
            invitation.email(),
            invitation.tokenHash(),
            invitation.createdBy(),
            invitation.expiresAt(),
            invitation.createdAt(),
            invitation.acceptedAt(),
            invitation.revoked()));
  }

  public List<Invitation> invitations(String workspaceId) {
    return invitations.findForWorkspace(workspaceId);
  }

  public List<Invitation> invitationsForEmail(String email) {
    return invitations.findPendingForEmail(email);
  }

  public Optional<Invitation> invitation(String id) {
    return Optional.ofNullable(invitations.findDetails(id));
  }

  public Optional<Invitation> invitationByHash(String hash) {
    return Optional.ofNullable(invitations.findByTokenHash(hash));
  }

  public void acceptInvitation(String id, String acceptedAt) {
    invitations.update(
        Wrappers.<InvitationDO>lambdaUpdate()
            .eq(InvitationDO::getId, id)
            .set(InvitationDO::getAcceptedAt, acceptedAt));
  }

  public void revokeInvitation(String workspaceId, String id) {
    invitations.update(
        Wrappers.<InvitationDO>lambdaUpdate()
            .eq(InvitationDO::getWorkspaceId, workspaceId)
            .eq(InvitationDO::getId, id)
            .isNull(InvitationDO::getAcceptedAt)
            .set(InvitationDO::getRevoked, true));
  }
}
