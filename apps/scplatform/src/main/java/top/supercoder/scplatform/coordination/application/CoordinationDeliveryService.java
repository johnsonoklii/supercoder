package top.supercoder.scplatform.coordination.application;

import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.supercoder.scplatform.coordination.domain.Coordination;
import top.supercoder.scplatform.coordination.domain.Coordination.*;
import top.supercoder.scplatform.coordination.domain.CoordinationRepository;
import top.supercoder.scplatform.shared.domain.BusinessException;
import top.supercoder.scplatform.task.application.TaskAccessService;

@Service
@Transactional(readOnly = true)
public class CoordinationDeliveryService {
  private final CoordinationRepository repository;
  private final CoordinationAccess access;
  private final TaskAccessService taskAccess;

  public CoordinationDeliveryService(
      CoordinationRepository repository, CoordinationAccess access, TaskAccessService taskAccess) {
    this.repository = repository;
    this.access = access;
    this.taskAccess = taskAccess;
  }

  public record Context(
      String rootId,
      String workspaceId,
      String title,
      String brief,
      long publishedRevision,
      long adoptedRevision,
      Baseline baseline,
      boolean canOpenRoom,
      boolean canDeliver,
      List<Delivery> deliveries) {}

  public record DeliveryInput(
      @NotBlank String requestId,
      @Min(1) long revision,
      @NotBlank @Size(max = 10000) String summary,
      @NotBlank @Pattern(regexp = "[a-fA-F0-9]{40}|[a-fA-F0-9]{64}") String commitSha,
      @NotBlank @Size(max = 10000) String testReport) {}

  public record ReviewInput(
      @Min(1) long revision, @NotNull Boolean accepted, @NotBlank @Size(max = 5000) String note) {}

  public Context context(String userId, String childId) {
    var child = taskAccess.permissions(userId, childId);
    var linked = repository.childLink(childId);
    if (linked.isEmpty()) return null;
    Link link = linked.get();
    Room room = access.room(link.rootId());
    var root = access.root(link.rootId());
    var baselines = repository.baselines(link.rootId());
    Baseline baseline =
        baselines.stream()
            .filter(value -> value.revision() == room.publishedRevision())
            .findFirst()
            .orElse(null);
    return new Context(
        link.rootId(),
        room.workspaceId(),
        root.title(),
        link.brief(),
        room.publishedRevision(),
        link.adoptedRevision(),
        baseline,
        repository.canRead(link.rootId(), userId),
        root.status() != top.supercoder.scplatform.task.domain.Issue.Status.DONE
            && (userId.equals(link.ownerId()) || child.projectAdmin()),
        repository.deliveries(link.rootId()).stream()
            .filter(value -> value.linkId().equals(link.id()))
            .toList());
  }

  private Link lockChild(String userId, String childId) {
    Link link = repository.childLink(childId).orElseThrow(BusinessException::missing);
    var permissions = taskAccess.lock(userId, childId);
    link = repository.childLink(childId).orElseThrow(BusinessException::missing);
    access.root(link.rootId()).requireOpenParent();
    if (!userId.equals(link.ownerId()) && !permissions.projectAdmin())
      throw BusinessException.forbidden();
    if (!repository.eligibleOwner(link)) throw BusinessException.conflict("协作负责人权限已失效，请联系主任务负责人处理");
    return link;
  }

  @Transactional
  public void adopt(String userId, String childId, long revision) {
    Link link = lockChild(userId, childId);
    Room room = access.room(link.rootId());
    Coordination.requireRevision(revision, room.publishedRevision());
    if (link.adoptedRevision() == revision) return;
    repository.updateLink(
        new Link(
            link.id(),
            link.rootId(),
            link.targetProjectId(),
            link.ownerId(),
            link.title(),
            link.brief(),
            link.state(),
            link.childId(),
            revision,
            link.createdBy(),
            link.createdAt()));
    access.notice(
        userId,
        link.rootId(),
        "子任务「" + link.title() + "」已读取并采用方案 V" + revision,
        NoticeKind.BASELINE,
        link.id());
  }

  @Transactional
  public Delivery deliver(String userId, String childId, DeliveryInput input) {
    Link link = lockChild(userId, childId);
    Room room = access.room(link.rootId());
    Coordination.requireRevision(input.revision(), room.publishedRevision());
    link.requireAdopted(room.publishedRevision());
    String id = CoordinationService.uuid(input.requestId());
    var previous = repository.delivery(id);
    if (previous.isPresent()) {
      Delivery value = previous.get();
      if (!value.linkId().equals(link.id())
          || !value.createdBy().equals(userId)
          || value.revision() != input.revision()
          || !value.summary().equals(input.summary().trim())
          || !value.commitSha().equals(input.commitSha())
          || !value.testReport().equals(input.testReport().trim()))
        throw BusinessException.conflict("交付请求标识已被不同内容使用");
      return value;
    }
    Delivery value =
        new Delivery(
            id,
            link.id(),
            input.revision(),
            input.summary().trim(),
            input.commitSha(),
            input.testReport().trim(),
            "SUBMITTED",
            null,
            null,
            null,
            userId,
            Instant.now().toString());
    repository.insertDelivery(value);
    access.notice(
        userId,
        link.rootId(),
        "子任务「" + link.title() + "」提交方案 V" + input.revision() + " 交付，等待联调与验收",
        NoticeKind.DELIVERY,
        link.id());
    return value;
  }

  @Transactional
  public void review(String userId, String rootId, String deliveryId, ReviewInput input) {
    Room room = access.lock(userId, rootId);
    access.requireManager(userId, rootId);
    Delivery delivery = repository.delivery(deliveryId).orElseThrow(BusinessException::missing);
    Link link =
        repository
            .link(delivery.linkId())
            .filter(value -> value.rootId().equals(rootId))
            .orElseThrow(BusinessException::missing);
    link.requireAdopted(room.publishedRevision());
    Coordination.requireRevision(input.revision(), room.publishedRevision());
    if (delivery.revision() != room.publishedRevision())
      throw BusinessException.conflict("不能验收旧方案交付，请先重新交付");
    Delivery newest =
        repository.deliveries(rootId).stream()
            .filter(value -> value.linkId().equals(link.id()))
            .findFirst()
            .orElseThrow();
    if (!newest.id().equals(deliveryId)) throw BusinessException.conflict("已有新交付，请验收最新交付");
    if (!delivery.state().equals("SUBMITTED")) throw BusinessException.conflict("该交付已处理，请刷新后查看");
    repository.reviewDelivery(
        deliveryId,
        input.accepted() ? "ACCEPTED" : "CHANGES_REQUESTED",
        input.note().trim(),
        userId,
        Instant.now().toString());
    access.notice(
        userId,
        rootId,
        (input.accepted() ? "验收通过" : "退回修复") + "「" + link.title() + "」：" + input.note().trim(),
        input.accepted() ? NoticeKind.DELIVERY : NoticeKind.CHANGES_REQUESTED,
        link.id());
  }
}
