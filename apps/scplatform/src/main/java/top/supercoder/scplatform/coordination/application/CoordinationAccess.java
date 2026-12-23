package top.supercoder.scplatform.coordination.application;

import java.util.List;
import org.springframework.stereotype.Service;
import top.supercoder.scplatform.collaboration.application.AccessService;
import top.supercoder.scplatform.collaboration.domain.CollaborationRepository;
import top.supercoder.scplatform.coordination.domain.Coordination.*;
import top.supercoder.scplatform.coordination.domain.CoordinationRepository;
import top.supercoder.scplatform.shared.domain.BusinessException;
import top.supercoder.scplatform.task.domain.Issue;
import top.supercoder.scplatform.task.domain.TaskRepository;

@Service
public class CoordinationAccess {
  private final CoordinationRepository repository;
  private final TaskRepository tasks;
  private final AccessService access;
  private final CollaborationRepository collaboration;

  public CoordinationAccess(
      CoordinationRepository repository,
      TaskRepository tasks,
      AccessService access,
      CollaborationRepository collaboration) {
    this.repository = repository;
    this.tasks = tasks;
    this.access = access;
    this.collaboration = collaboration;
  }

  public Room room(String rootId) {
    return repository.room(rootId).orElseThrow(BusinessException::missing);
  }

  public Issue root(String rootId) {
    Issue root = tasks.find(rootId).orElseThrow(BusinessException::missing);
    if (root.kind() != Issue.Kind.COORDINATION) throw BusinessException.invalid("该任务不是协调任务");
    if (repository.managers(rootId).isEmpty()) throw BusinessException.forbidden();
    return root;
  }

  public Room read(String userId, String rootId) {
    Room room = room(rootId);
    if (!repository.canRead(rootId, userId)) throw BusinessException.forbidden();
    return room;
  }

  public Room lock(String userId, String rootId) {
    Room room = room(rootId);
    access.lockWorkspace(room.workspaceId(), userId);
    String projectId = tasks.find(rootId).orElseThrow(BusinessException::missing).projectId();
    collaboration.lockProject(projectId);
    read(userId, rootId);
    root(rootId).requireOpenParent();
    return room(rootId);
  }

  public boolean manager(String userId, String rootId) {
    return repository.managers(rootId).stream().anyMatch(member -> member.id().equals(userId));
  }

  public void requireManager(String userId, String rootId) {
    if (!manager(userId, rootId)) throw BusinessException.forbidden();
  }

  public List<Link> accepted(String rootId) {
    return repository.links(rootId).stream()
        .filter(link -> link.state().equals("ACCEPTED"))
        .toList();
  }

  public List<String> required(String rootId) {
    Issue root = root(rootId);
    String owner = root.assigneeId() == null ? root.createdBy() : root.assigneeId();
    if (repository.managers(rootId).stream().noneMatch(member -> member.id().equals(owner)))
      throw BusinessException.conflict("主任务负责人已离开，请先调整协作关系并指定有效负责人");
    var required = new java.util.LinkedHashSet<String>();
    required.add(owner);
    for (Link link : accepted(rootId)) {
      if (!repository.eligibleOwner(link))
        throw BusinessException.conflict("有子任务负责人已失去权限，请取消失效协作关系后重新邀请");
      required.add(link.ownerId());
    }
    return List.copyOf(required);
  }

  public void notice(String actor, String rootId, String detail) {
    notice(actor, rootId, detail, NoticeKind.ACTIVITY, null);
  }

  public void notice(String actor, String rootId, String detail, NoticeKind kind, String linkId) {
    var users = new java.util.LinkedHashSet<String>();
    repository.managers(rootId).forEach(member -> users.add(member.id()));
    repository.participants(rootId).forEach(member -> users.add(member.id()));
    users.remove(actor);
    String timestamp = java.time.Instant.now().toString();
    String notice = preview(detail, 1000);
    users.forEach(user -> repository.notice(rootId, user, notice, timestamp, kind, linkId));
    repository.event(rootId, actor, detail, timestamp);
  }

  private String preview(String text, int maximum) {
    return text.codePointCount(0, text.length()) <= maximum
        ? text
        : text.substring(0, text.offsetByCodePoints(0, maximum - 1)) + "…";
  }
}
