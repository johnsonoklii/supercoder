package top.supercoder.scplatform.activity.infrastructure;

import java.util.*;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;
import top.supercoder.scplatform.activity.domain.*;
import top.supercoder.scplatform.activity.domain.Activity.*;
import top.supercoder.scplatform.activity.infrastructure.data.ActivityDO;
import top.supercoder.scplatform.activity.infrastructure.mapper.ActivityMapper;

@Repository
public class MybatisActivityRepository implements ActivityRepository {
  private final ActivityMapper mapper;
  private final ObjectMapper json;

  public MybatisActivityRepository(ActivityMapper mapper, ObjectMapper json) {
    this.mapper = mapper;
    this.json = json;
  }

  public long append(
      String workspaceId,
      String projectId,
      String issueId,
      String actorId,
      String action,
      String subjectId,
      String detail,
      List<Change> changes,
      String timestamp) {
    ActivityDO row =
        new ActivityDO(
            null,
            workspaceId,
            projectId,
            issueId,
            actorId,
            null,
            action,
            subjectId,
            null,
            detail,
            json.writeValueAsString(changes),
            timestamp);
    mapper.insert(row);
    return row.getId();
  }

  public Optional<Resource> resource(String userId, ResourceKind kind, String id) {
    return Optional.ofNullable(mapper.resource(userId, kind, id));
  }

  public List<Activity> list(ResourceKind kind, String id, long before, int limit) {
    return mapper.history(kind, id, before, limit).stream()
        .map(
            row ->
                new Activity(
                    row.getId(),
                    row.getWorkspaceId(),
                    row.getProjectId(),
                    row.getIssueId(),
                    row.getActorId(),
                    row.getActorName(),
                    row.getAction(),
                    row.getSubjectId(),
                    row.getSubjectName(),
                    row.getDetail(),
                    List.of(json.readValue(row.getChanges(), Change[].class)),
                    row.getCreatedAt()))
        .toList();
  }

  public List<Resource> archives(
      String userId, ResourceKind kind, String parentId, long before, int limit) {
    return mapper.archives(userId, kind, parentId, before, limit);
  }
}
