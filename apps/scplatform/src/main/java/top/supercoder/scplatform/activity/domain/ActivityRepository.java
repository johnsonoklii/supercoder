package top.supercoder.scplatform.activity.domain;

import java.util.List;
import java.util.Optional;
import top.supercoder.scplatform.activity.domain.Activity.*;

public interface ActivityRepository {
  long append(
      String workspaceId,
      String projectId,
      String issueId,
      String actorId,
      String action,
      String subjectId,
      String detail,
      List<Change> changes,
      String timestamp);

  Optional<Resource> resource(String userId, ResourceKind kind, String id);

  List<Activity> list(ResourceKind kind, String id, long before, int limit);

  List<Resource> archives(
      String userId, ResourceKind kind, String parentId, long before, int limit);
}
