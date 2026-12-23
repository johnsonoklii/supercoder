package top.supercoder.scplatform.collaboration.domain;

import java.util.*;
import top.supercoder.scplatform.collaboration.domain.Collaboration.*;

public interface CollaborationRepository {
  List<Workspace> workspaces(String userId);

  Optional<Workspace> workspace(String id, String userId);

  void createWorkspace(Workspace workspace);

  void renameWorkspace(String id, String name);

  void lockWorkspace(String id);

  List<Member> workspaceMembers(String id);

  void saveWorkspaceMember(String workspaceId, String userId, Role role);

  void removeWorkspaceMember(String workspaceId, String userId);

  boolean hasActiveWorkspaceAssignments(String workspaceId, String userId);

  boolean isSoleProjectAdmin(String workspaceId, String userId);

  List<Project> projects(String workspaceId, String userId);

  Optional<Project> project(String id, String userId);

  Optional<Project> projectIncludingArchived(String id, String userId);

  void changeArchive(String id, boolean archived, String actorId, String reason, String timestamp);

  Optional<String> projectWorkspace(String id);

  void lockProject(String id);

  void createProject(Project project, String creatorId);

  void updateProject(Project project);

  boolean hasGitConnection(String projectId);

  void archiveProject(String id);

  boolean hasActiveProjectTasks(String id);

  List<Member> projectMembers(String id);

  void saveProjectMember(String projectId, String userId, Role role);

  void removeProjectMember(String projectId, String userId);

  boolean hasActiveProjectAssignments(String projectId, String userId);

  void saveInvitation(Invitation invitation);

  List<Invitation> invitations(String workspaceId);

  List<Invitation> invitationsForEmail(String email);

  Optional<Invitation> invitation(String id);

  Optional<Invitation> invitationByHash(String hash);

  void acceptInvitation(String id, String acceptedAt);

  void revokeInvitation(String workspaceId, String id);
}
