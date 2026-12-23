package top.supercoder.scplatform.coordination.application;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.supercoder.scplatform.collaboration.application.AccessService;
import top.supercoder.scplatform.collaboration.domain.CollaborationRepository;
import top.supercoder.scplatform.coordination.domain.Coordination;
import top.supercoder.scplatform.coordination.domain.Coordination.*;
import top.supercoder.scplatform.coordination.domain.CoordinationRepository;
import top.supercoder.scplatform.shared.domain.*;
import top.supercoder.scplatform.task.application.TaskService;
import top.supercoder.scplatform.task.domain.Issue;
import top.supercoder.scplatform.task.domain.TaskRepository;

@Service
@Transactional(readOnly = true)
public class CoordinationService {
  @Transactional
  public void readAllNotices(String userId) {
    repository.readAllNotices(userId, now());
  }

  private final CoordinationRepository repository;
  private final CoordinationAccess permission;
  private final AccessService access;
  private final CollaborationRepository collaboration;
  private final TaskRepository tasks;
  private final TaskService taskService;

  public CoordinationService(
      CoordinationRepository repository,
      CoordinationAccess permission,
      AccessService access,
      CollaborationRepository collaboration,
      TaskRepository tasks,
      TaskService taskService) {
    this.repository = repository;
    this.permission = permission;
    this.access = access;
    this.collaboration = collaboration;
    this.tasks = tasks;
    this.taskService = taskService;
  }

  public record Index(List<Summary> rooms, List<Invitation> invitations) {}

  public record LinkView(
      String id,
      String title,
      String brief,
      String projectId,
      String projectName,
      String projectKey,
      String ownerId,
      String ownerName,
      String state,
      String childId,
      Long childNumber,
      String childStatus,
      long adoptedRevision,
      boolean accessible,
      boolean eligible) {}

  public record BaselineView(Baseline baseline, List<String> confirmedBy) {}

  public record View(
      String id,
      String workspaceId,
      String projectId,
      String projectKey,
      long number,
      String title,
      String description,
      String acceptance,
      String status,
      long taskVersion,
      boolean manager,
      String ownerId,
      long revision,
      long publishedRevision,
      List<Member> requiredConfirmers,
      List<LinkView> links,
      List<BaselineView> baselines,
      List<Delivery> deliveries,
      List<Event> events) {}

  public record RequestInput(
      @NotBlank String requestId,
      @NotBlank @Size(max = 12) String projectKey,
      @NotBlank @Email @Size(max = 254) String ownerEmail,
      @NotBlank @Size(max = 200) String title,
      @NotBlank @Size(max = 10000) String brief,
      @Min(0) long revision) {}

  public record AcceptInput(@Size(max = 36) String existingIssueId) {}

  public record BaselineInput(
      @NotBlank String requestId,
      @Min(0) long revision,
      @NotBlank @Size(max = 20000) String requirements,
      @NotBlank @Size(max = 20000) String protocol,
      @NotBlank @Size(max = 10000) String acceptance) {}

  public record RevisionInput(@Min(1) long revision) {}

  public record ReasonInput(@NotBlank @Size(max = 2000) String reason) {}

  public record SendInput(
      @NotBlank String clientMessageId, @NotBlank @Size(max = 10000) String body) {}

  public record FinishInput(
      @Min(0) long taskVersion, @Min(1) long revision, @NotBlank @Size(max = 2000) String note) {}

  public record StatusInput(@NotNull Issue.Status status, @NotNull @Min(0) Long taskVersion) {}

  public enum NoticeDestination {
    INVITATION,
    BASELINE,
    DELIVERIES,
    TASK,
    ACTIVITY
  }

  public record NoticeView(
      String id,
      String rootId,
      String workspaceId,
      String title,
      String detail,
      String createdAt,
      String readAt,
      NoticeDestination destination,
      String projectId,
      String issueId) {}

  @Transactional
  public void changeStatus(String userId, String rootId, StatusInput input) {
    Issue root = taskService.lock(userId, rootId);
    permission.read(userId, rootId);
    permission.requireManager(userId, rootId);
    if (root.kind() != Issue.Kind.COORDINATION) throw BusinessException.invalid("该任务不是协调任务");
    root.requireVersion(input.taskVersion());
    root.requireDirectCompletionAllowed(input.status(), 0);
    if (root.status() == input.status()) return;
    taskService.update(
        userId,
        rootId,
        new TaskService.Input(
            root.title(),
            root.description(),
            root.acceptance(),
            input.status(),
            root.assigneeId(),
            root.branch(),
            root.parentId(),
            input.taskVersion(),
            null,
            root.kind()));
    permission.notice(
        userId,
        rootId,
        (root.status() == Issue.Status.DONE ? "重新打开协调任务，" : "")
            + "任务状态："
            + statusLabel(root.status())
            + " → "
            + statusLabel(input.status()));
  }

  private String statusLabel(Issue.Status status) {
    return switch (status) {
      case BACKLOG -> "待规划";
      case READY -> "待开始";
      case IN_PROGRESS -> "进行中";
      case IN_REVIEW -> "待验收";
      case DONE -> "已完成";
    };
  }

  public Index index(String userId, String workspaceId) {
    access.workspace(workspaceId, userId);
    return new Index(
        repository.rooms(workspaceId, userId), repository.invitations(workspaceId, userId));
  }

  public View get(String userId, String rootId) {
    Room room = permission.read(userId, rootId);
    Issue root = permission.root(rootId);
    var source =
        collaboration.projectIncludingArchived(root.projectId(), root.createdBy()).orElse(null);
    String projectKey = source == null ? "TASK" : source.projectKey();
    List<LinkView> links =
        repository.links(rootId).stream()
            .map(
                link -> {
                  var target =
                      collaboration
                          .projectIncludingArchived(link.targetProjectId(), link.ownerId())
                          .orElse(null);
                  var owner =
                      collaboration.projectMembers(link.targetProjectId()).stream()
                          .filter(member -> member.id().equals(link.ownerId()))
                          .findFirst()
                          .orElse(null);
                  Issue child =
                      link.childId() == null
                          ? null
                          : tasks.findIncludingArchived(link.childId()).orElse(null);
                  return new LinkView(
                      link.id(),
                      link.title(),
                      link.brief(),
                      link.targetProjectId(),
                      target == null ? "原项目" : target.name(),
                      target == null ? "TASK" : target.projectKey(),
                      link.ownerId(),
                      owner == null ? "已离开成员" : owner.displayName(),
                      link.state(),
                      link.childId(),
                      child == null ? null : child.number(),
                      child == null ? null : child.status().name(),
                      link.adoptedRevision(),
                      child != null && repository.childAccessible(child.id(), userId),
                      repository.eligibleOwner(link));
                })
            .toList();
    List<BaselineView> baselines =
        repository.baselines(rootId).stream()
            .map(
                baseline ->
                    new BaselineView(
                        baseline,
                        repository.confirmations(baseline.id()).stream()
                            .map(Confirmation::userId)
                            .toList()))
            .toList();
    List<Member> required = new ArrayList<>();
    String owner = root.assigneeId() == null ? root.createdBy() : root.assigneeId();
    var all = new ArrayList<Member>(repository.managers(rootId));
    all.addAll(repository.participants(rootId));
    Set<String> ids = new LinkedHashSet<>();
    ids.add(owner);
    permission.accepted(rootId).forEach(link -> ids.add(link.ownerId()));
    for (String id : ids)
      required.add(
          all.stream()
              .filter(member -> member.id().equals(id))
              .findFirst()
              .orElse(new Member(id, "已失效负责人")));
    return new View(
        root.id(),
        room.workspaceId(),
        root.projectId(),
        projectKey,
        root.number(),
        root.title(),
        root.description(),
        root.acceptance(),
        root.status().name(),
        root.version(),
        permission.manager(userId, rootId),
        owner,
        room.revision(),
        room.publishedRevision(),
        required,
        links,
        baselines,
        repository.deliveries(rootId),
        repository.events(rootId, 0));
  }

  @Transactional
  public Link request(String userId, String rootId, RequestInput input) {
    Room room = permission.lock(userId, rootId);
    permission.requireManager(userId, rootId);
    String requestId = uuid(input.requestId());
    Target target =
        repository
            .target(
                room.workspaceId(),
                input.projectKey().trim().toUpperCase(Locale.ROOT),
                input.ownerEmail().trim())
            .orElseThrow(() -> BusinessException.invalid("目标项目或负责人不可用，请确认同工作空间的项目标识及成员邮箱"));
    var existing = repository.link(requestId);
    if (existing.isPresent()) {
      Link link = existing.get();
      if (!link.rootId().equals(rootId)
          || !link.createdBy().equals(userId)
          || !link.targetProjectId().equals(target.id())
          || !link.ownerId().equals(target.ownerId())
          || !link.title().equals(input.title().trim())
          || !link.brief().equals(input.brief().trim()))
        throw BusinessException.conflict("重复请求标识与原协作邀请不一致");
      return link;
    }
    Coordination.requireRevision(input.revision(), room.revision());
    if (room.revision() > 0) throw BusinessException.conflict("已进入方案确认，请先完成本轮协作；新增范围需另建协调任务");
    if (repository.links(rootId).stream()
            .filter(link -> Set.of("PENDING", "ACCEPTED").contains(link.state()))
            .count()
        >= 30) throw BusinessException.invalid("本轮最多关联 30 个开发子任务");
    Link link =
        new Link(
            requestId,
            rootId,
            target.id(),
            target.ownerId(),
            input.title().trim(),
            input.brief().trim(),
            "PENDING",
            null,
            0,
            userId,
            now());
    repository.insertLink(link);
    permission.notice(userId, rootId, "发起开发子任务邀请：" + link.title());
    repository.notice(
        rootId,
        link.ownerId(),
        "待接受跨项目开发任务：" + link.title(),
        now(),
        NoticeKind.INVITATION,
        link.id());
    return link;
  }

  @Transactional
  public Link accept(String userId, String linkId, AcceptInput input) {
    Link link = repository.link(linkId).orElseThrow(BusinessException::missing);
    Room room = permission.room(link.rootId());
    access.lockWorkspace(room.workspaceId(), userId);
    link = repository.link(linkId).orElseThrow();
    if (!userId.equals(link.ownerId()) || !repository.eligibleOwner(link))
      throw BusinessException.forbidden();
    access.project(link.targetProjectId(), userId);
    if (link.state().equals("ACCEPTED")) return link;
    link.requirePending();
    permission.root(link.rootId()).requireOpenParent();
    if (permission.room(link.rootId()).publishedRevision() > 0)
      throw BusinessException.conflict("方案已确认，不能在当前版本加入新任务");
    String existing = Fields.optionalId(input.existingIssueId());
    Issue child;
    if (existing == null) {
      child =
          taskService.create(
              userId,
              link.targetProjectId(),
              new TaskService.Input(
                  link.title(),
                  link.brief(),
                  "",
                  Issue.Status.BACKLOG,
                  userId,
                  "",
                  null,
                  null,
                  null,
                  Issue.Kind.DEVELOPMENT));
    } else {
      child = taskService.lock(userId, existing);
      if (!child.projectId().equals(link.targetProjectId())
          || !userId.equals(child.assigneeId())
          || child.parentId() != null
          || child.kind() != Issue.Kind.DEVELOPMENT
          || tasks.children(child.id()) > 0
          || !Set.of(Issue.Status.BACKLOG, Issue.Status.READY).contains(child.status())
          || repository.childLink(child.id()).isPresent())
        throw BusinessException.invalid("仅可关联自己负责、同目标项目且未开始的独立开发任务");
    }
    Link accepted = changed(link, "ACCEPTED", child.id(), 0);
    repository.updateLink(accepted);
    permission.notice(userId, link.rootId(), "接受协作并加入共同会话：" + link.title());
    return accepted;
  }

  @Transactional
  public void reject(String userId, String linkId, ReasonInput input) {
    Link link = repository.link(linkId).orElseThrow(BusinessException::missing);
    access.lockWorkspace(permission.room(link.rootId()).workspaceId(), userId);
    link = repository.link(linkId).orElseThrow();
    if (!userId.equals(link.ownerId()) || !repository.eligibleOwner(link))
      throw BusinessException.forbidden();
    link.requirePending();
    repository.updateLink(changed(link, "REJECTED", null, 0));
    permission.notice(
        userId, link.rootId(), "拒绝协作邀请「" + link.title() + "」：" + input.reason().trim());
  }

  @Transactional
  public void cancel(String userId, String rootId, String linkId, ReasonInput input) {
    Room room = permission.lock(userId, rootId);
    permission.requireManager(userId, rootId);
    Link link =
        repository
            .link(linkId)
            .filter(value -> value.rootId().equals(rootId))
            .orElseThrow(BusinessException::missing);
    if (!Set.of("PENDING", "ACCEPTED").contains(link.state()))
      throw BusinessException.conflict("该协作关系已结束");
    repository.updateLink(changed(link, "CANCELLED", link.childId(), link.adoptedRevision()));
    if (room.revision() > 0) {
      Baseline previous = latest(rootId);
      repository.insertBaseline(
          new Baseline(
              UUID.randomUUID().toString(),
              rootId,
              room.revision() + 1,
              previous.requirements(),
              previous.protocol(),
              previous.acceptance(),
              userId,
              now()));
      repository.updateRoom(new Room(rootId, room.workspaceId(), room.revision() + 1, 0));
    }
    permission.notice(
        userId, rootId, "取消协作「" + link.title() + "」，原交付与方案需重新核对：" + input.reason().trim());
  }

  @Transactional
  public Baseline draft(String userId, String rootId, BaselineInput input) {
    Room room = permission.lock(userId, rootId);
    permission.requireManager(userId, rootId);
    String id = uuid(input.requestId());
    var existing =
        repository.baselines(rootId).stream().filter(value -> value.id().equals(id)).findFirst();
    if (existing.isPresent()) {
      Baseline value = existing.get();
      if (!value.createdBy().equals(userId)
          || !value.requirements().equals(input.requirements().trim())
          || !value.protocol().equals(input.protocol().trim())
          || !value.acceptance().equals(input.acceptance().trim()))
        throw BusinessException.conflict("重复请求标识与原方案不一致");
      return value;
    }
    Coordination.requireRevision(input.revision(), room.revision());
    if (permission.accepted(rootId).isEmpty()
        || repository.links(rootId).stream().anyMatch(link -> link.state().equals("PENDING")))
      throw BusinessException.conflict("请先完成子任务邀请与接受，再编写共同方案");
    Baseline value =
        new Baseline(
            id,
            rootId,
            room.revision() + 1,
            input.requirements().trim(),
            input.protocol().trim(),
            input.acceptance().trim(),
            userId,
            now());
    repository.insertBaseline(value);
    repository.updateRoom(
        new Room(rootId, room.workspaceId(), value.revision(), room.publishedRevision()));
    permission.notice(userId, rootId, "发布待确认协作方案 V" + value.revision(), NoticeKind.BASELINE, null);
    return value;
  }

  @Transactional
  public void confirm(String userId, String rootId, long revision) {
    Room room = permission.lock(userId, rootId);
    Coordination.requireRevision(revision, room.revision());
    List<String> required = permission.required(rootId);
    if (!required.contains(userId)) throw BusinessException.forbidden();
    Baseline baseline = latest(rootId);
    if (repository.confirmations(baseline.id()).stream()
        .noneMatch(value -> value.userId().equals(userId))) {
      repository.confirm(
          new Confirmation(UUID.randomUUID().toString(), baseline.id(), userId, now()));
      permission.notice(userId, rootId, "负责人确认方案 V" + revision, NoticeKind.BASELINE, null);
    }
  }

  @Transactional
  public void publish(String userId, String rootId, long revision) {
    Room room = permission.lock(userId, rootId);
    permission.requireManager(userId, rootId);
    Coordination.requireRevision(revision, room.revision());
    if (room.publishedRevision() == revision) return;
    if (repository.links(rootId).stream().anyMatch(link -> link.state().equals("PENDING")))
      throw BusinessException.conflict("请先处理全部待接受的子任务邀请");
    if (permission.accepted(rootId).isEmpty()) throw BusinessException.conflict("请至少建立一个开发子任务");
    Baseline baseline = latest(rootId);
    Coordination.requireCompleteConfirmations(
        permission.required(rootId),
        repository.confirmations(baseline.id()).stream().map(Confirmation::userId).toList());
    repository.updateRoom(new Room(rootId, room.workspaceId(), revision, revision));
    permission.notice(
        userId, rootId, "方案 V" + revision + " 已确认并同步，请子任务负责人读取后明确采用", NoticeKind.BASELINE, null);
  }

  public List<TaskRepository.Message> messages(String userId, String rootId, long before) {
    permission.read(userId, rootId);
    return tasks.messages(rootId, Math.max(0, before), 0, 50);
  }

  @Transactional
  public TaskRepository.Message send(String userId, String rootId, SendInput input) {
    permission.lock(userId, rootId);
    String id = uuid(input.clientMessageId());
    String body = Fields.text(input.body(), "消息", 10000, true);
    var previous = tasks.message(rootId, id);
    if (previous.isPresent()) {
      if (!previous.get().authorId().equals(userId) || !previous.get().body().equals(body))
        throw BusinessException.conflict("消息请求标识已使用");
      return previous.get();
    }
    tasks.send(rootId, userId, id, body, now());
    return tasks.message(rootId, id).orElseThrow();
  }

  @Transactional
  public void finish(String userId, String rootId, FinishInput input) {
    Room room = permission.lock(userId, rootId);
    permission.requireManager(userId, rootId);
    Issue root = permission.root(rootId);
    root.requireVersion(input.taskVersion());
    Coordination.requireRevision(input.revision(), room.publishedRevision());
    if (room.revision() != room.publishedRevision())
      throw BusinessException.conflict("有新方案待确认，不能验收旧方案");
    List<Link> links = permission.accepted(rootId);
    if (links.isEmpty()
        || repository.links(rootId).stream().anyMatch(link -> link.state().equals("PENDING")))
      throw BusinessException.conflict("请先完成子任务协作");
    permission.required(rootId);
    List<Delivery> deliveries = repository.deliveries(rootId);
    for (Link link : links) {
      link.requireAdopted(room.publishedRevision());
      Delivery latest =
          deliveries.stream()
              .filter(value -> value.linkId().equals(link.id()))
              .findFirst()
              .orElseThrow(() -> BusinessException.conflict("存在尚未交付的子任务"));
      if (latest.revision() != room.publishedRevision() || !latest.state().equals("ACCEPTED"))
        throw BusinessException.conflict("请先验收所有子任务的最新方案交付");
    }
    tasks.accept(rootId, userId, Fields.text(input.note(), "整体验收说明", 2000, true), now());
    permission.notice(userId, rootId, "整体验收完成：" + input.note().trim());
  }

  public List<NoticeView> notices(String userId, String workspaceId) {
    if (workspaceId != null) access.workspace(workspaceId, userId);
    return repository.notices(workspaceId, userId).stream()
        .map(notice -> noticeView(userId, notice))
        .toList();
  }

  private NoticeView noticeView(String userId, Notice notice) {
    NoticeDestination destination = NoticeDestination.INVITATION;
    String projectId = null;
    String issueId = null;
    if (notice.canOpenRoom()) {
      destination =
          switch (notice.kind()) {
            case BASELINE -> NoticeDestination.BASELINE;
            case DELIVERY, CHANGES_REQUESTED -> NoticeDestination.DELIVERIES;
            case INVITATION, ACTIVITY -> NoticeDestination.ACTIVITY;
          };
      if (notice.kind() == NoticeKind.CHANGES_REQUESTED && notice.linkId() != null) {
        var link =
            repository
                .link(notice.linkId())
                .filter(value -> value.rootId().equals(notice.rootId()))
                .filter(value -> value.state().equals("ACCEPTED"))
                .filter(
                    value ->
                        value.childId() != null
                            && repository.childAccessible(value.childId(), userId));
        if (link.isPresent()) {
          destination = NoticeDestination.TASK;
          projectId = link.get().targetProjectId();
          issueId = link.get().childId();
        }
      }
    }
    return new NoticeView(
        notice.id(),
        notice.rootId(),
        notice.workspaceId(),
        notice.title(),
        notice.detail(),
        notice.createdAt(),
        notice.readAt(),
        destination,
        projectId,
        issueId);
  }

  @Transactional
  public void readNotice(String userId, String id) {
    repository.readNotice(id, userId, now());
  }

  public Baseline latest(String rootId) {
    return repository.baselines(rootId).stream()
        .findFirst()
        .orElseThrow(() -> BusinessException.conflict("请先创建协作方案"));
  }

  private Link changed(Link link, String state, String childId, long revision) {
    return new Link(
        link.id(),
        link.rootId(),
        link.targetProjectId(),
        link.ownerId(),
        link.title(),
        link.brief(),
        state,
        childId,
        revision,
        link.createdBy(),
        link.createdAt());
  }

  private static String now() {
    return Instant.now().toString();
  }

  public static String uuid(String value) {
    try {
      return UUID.fromString(value).toString();
    } catch (IllegalArgumentException | NullPointerException exception) {
      throw BusinessException.invalid("请求标识必须为 UUID");
    }
  }
}
