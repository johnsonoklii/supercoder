package top.supercoder.scplatform.collaboration.application;

import org.springframework.stereotype.Service;
import top.supercoder.scplatform.collaboration.domain.Collaboration.*;
import top.supercoder.scplatform.collaboration.domain.CollaborationRepository;
import top.supercoder.scplatform.shared.domain.BusinessException;

@Service
public class AccessService {
  private final CollaborationRepository repository;

  public AccessService(CollaborationRepository repository) {
    this.repository = repository;
  }

  public Workspace workspace(String id, String userId) {
    return repository.workspace(id, userId).orElseThrow(BusinessException::forbidden);
  }

  public Workspace workspaceAdmin(String id, String userId) {
    Workspace workspace = workspace(id, userId);
    if (workspace.role() != Role.ADMIN) throw BusinessException.forbidden();
    return workspace;
  }

  public Project project(String id, String userId) {
    Project project = repository.project(id, userId).orElseThrow(BusinessException::forbidden);
    workspace(project.workspaceId(), userId);
    return project;
  }

  public Project projectAdmin(String id, String userId) {
    Project project = project(id, userId);
    if (project.role() != Role.ADMIN) throw BusinessException.forbidden();
    return project;
  }

  public Workspace lockWorkspace(String id, String userId) {
    repository.lockWorkspace(id);
    return workspace(id, userId);
  }

  public Project lockProject(String id, String userId) {
    String workspaceId = repository.projectWorkspace(id).orElseThrow(BusinessException::missing);
    lockWorkspace(workspaceId, userId);
    repository.lockProject(id);
    return project(id, userId);
  }

  public void requireProjectMember(String projectId, String userId) {
    if (userId != null
        && repository.projectMembers(projectId).stream()
            .noneMatch(member -> member.id().equals(userId))) {
      throw BusinessException.invalid("负责人必须是项目成员");
    }
  }
}
