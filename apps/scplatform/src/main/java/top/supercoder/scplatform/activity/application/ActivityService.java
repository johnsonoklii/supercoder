package top.supercoder.scplatform.activity.application;

import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import top.supercoder.scplatform.activity.domain.*;
import top.supercoder.scplatform.activity.domain.Activity.*;
import top.supercoder.scplatform.shared.domain.BusinessException;

@Service
@Transactional(readOnly = true)
public class ActivityService {
  private final ActivityRepository repository;

  public ActivityService(ActivityRepository repository) {
    this.repository = repository;
  }

  public Resource requireRead(String userId, ResourceKind kind, String id) {
    Resource resource =
        repository.resource(userId, kind, id).orElseThrow(BusinessException::missing);
    if (!resource.readable()) throw BusinessException.forbidden();
    return resource;
  }

  public Resource requireAdmin(String userId, ResourceKind kind, String id) {
    Resource resource = requireRead(userId, kind, id);
    if (!resource.admin()) throw BusinessException.forbidden();
    return resource;
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public long record(
      String userId,
      ResourceKind kind,
      String id,
      String action,
      String subjectId,
      String detail,
      List<Change> changes) {
    Resource resource =
        repository.resource(userId, kind, id).orElseThrow(BusinessException::missing);
    return repository.append(
        resource.workspaceId(),
        resource.projectId(),
        resource.issueId(),
        userId,
        action,
        subjectId,
        detail == null ? "" : detail,
        changes,
        Instant.now().toString());
  }

  public List<Activity> list(String userId, ResourceKind kind, String id, long before) {
    if (kind == ResourceKind.PROJECT) requireAdmin(userId, kind, id);
    else requireRead(userId, kind, id);
    return repository.list(kind, id, Math.max(0, before), 50);
  }

  public List<Resource> archives(String userId, ResourceKind kind, String parentId, long offset) {
    if (kind == ResourceKind.ISSUE) requireAdmin(userId, ResourceKind.PROJECT, parentId);
    return repository.archives(userId, kind, parentId, Math.max(0, offset), 50);
  }
}
