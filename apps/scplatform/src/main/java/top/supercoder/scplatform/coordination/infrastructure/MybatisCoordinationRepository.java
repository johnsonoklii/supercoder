package top.supercoder.scplatform.coordination.infrastructure;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import top.supercoder.scplatform.coordination.domain.Coordination.*;
import top.supercoder.scplatform.coordination.domain.CoordinationRepository;
import top.supercoder.scplatform.coordination.infrastructure.data.*;
import top.supercoder.scplatform.coordination.infrastructure.mapper.*;

@Repository
public class MybatisCoordinationRepository implements CoordinationRepository {
  public void readAllNotices(String userId, String timestamp) {
    notices.update(
        null,
        Wrappers.<NoticeDO>lambdaUpdate()
            .eq(NoticeDO::getUserId, userId)
            .isNull(NoticeDO::getReadAt)
            .le(NoticeDO::getCreatedAt, timestamp)
            .set(NoticeDO::getReadAt, timestamp));
  }

  private final RoomMapper rooms;
  private final LinkMapper links;
  private final BaselineMapper baselines;
  private final ConfirmationMapper confirmations;
  private final DeliveryMapper deliveries;
  private final NoticeMapper notices;

  public MybatisCoordinationRepository(
      RoomMapper rooms,
      LinkMapper links,
      BaselineMapper baselines,
      ConfirmationMapper confirmations,
      DeliveryMapper deliveries,
      NoticeMapper notices) {
    this.rooms = rooms;
    this.links = links;
    this.baselines = baselines;
    this.confirmations = confirmations;
    this.deliveries = deliveries;
    this.notices = notices;
  }

  public Optional<Room> room(String id) {
    return Optional.ofNullable(rooms.selectById(id))
        .map(
            row ->
                new Room(
                    row.getIssueId(),
                    row.getWorkspaceId(),
                    row.getRevision(),
                    row.getPublishedRevision()));
  }

  public void updateRoom(Room room) {
    rooms.updateById(
        new RoomDO(room.issueId(), room.workspaceId(), room.revision(), room.publishedRevision()));
  }

  public List<Summary> rooms(String workspaceId, String userId) {
    return rooms.rooms(workspaceId, userId);
  }

  public List<Invitation> invitations(String workspaceId, String userId) {
    return rooms.invitations(workspaceId, userId);
  }

  public boolean canRead(String rootId, String userId) {
    return rooms.countReaders(rootId, userId) > 0;
  }

  public Optional<Target> target(String workspaceId, String projectKey, String ownerEmail) {
    return Optional.ofNullable(rooms.target(workspaceId, projectKey, ownerEmail));
  }

  public List<Member> managers(String rootId) {
    return rooms.managers(rootId);
  }

  public List<Member> participants(String rootId) {
    return rooms.participants(rootId);
  }

  private Link link(LinkDO row) {
    return new Link(
        row.getId(),
        row.getRootId(),
        row.getTargetProjectId(),
        row.getOwnerId(),
        row.getTitle(),
        row.getBrief(),
        row.getState(),
        row.getChildId(),
        row.getAdoptedRevision(),
        row.getCreatedBy(),
        row.getCreatedAt());
  }

  public List<Link> links(String rootId) {
    return links
        .selectList(
            Wrappers.<LinkDO>lambdaQuery()
                .eq(LinkDO::getRootId, rootId)
                .orderByAsc(LinkDO::getCreatedAt)
                .orderByAsc(LinkDO::getId))
        .stream()
        .map(this::link)
        .toList();
  }

  public Optional<Link> link(String id) {
    return Optional.ofNullable(links.selectById(id)).map(this::link);
  }

  public Optional<Link> childLink(String childId) {
    return Optional.ofNullable(
            links.selectOne(
                Wrappers.<LinkDO>lambdaQuery()
                    .eq(LinkDO::getChildId, childId)
                    .eq(LinkDO::getState, "ACCEPTED")))
        .map(this::link);
  }

  public boolean eligibleOwner(Link link) {
    return rooms.countEligibleOwner(link) > 0;
  }

  public boolean childAccessible(String childId, String userId) {
    return rooms.countChildReaders(childId, userId) > 0;
  }

  private LinkDO data(Link link) {
    return new LinkDO(
        link.id(),
        link.rootId(),
        link.targetProjectId(),
        link.ownerId(),
        link.title(),
        link.brief(),
        link.state(),
        link.childId(),
        link.adoptedRevision(),
        link.createdBy(),
        link.createdAt(),
        link.state().equals("ACCEPTED") ? link.childId() : null);
  }

  public void insertLink(Link link) {
    links.insert(data(link));
  }

  public void updateLink(Link link) {
    links.updateById(data(link));
  }

  private Baseline baseline(BaselineDO row) {
    return new Baseline(
        row.getId(),
        row.getRootId(),
        row.getRevision(),
        row.getRequirements(),
        row.getProtocol(),
        row.getAcceptance(),
        row.getCreatedBy(),
        row.getCreatedAt());
  }

  public void insertBaseline(Baseline baseline) {
    baselines.insert(
        new BaselineDO(
            baseline.id(),
            baseline.rootId(),
            baseline.revision(),
            baseline.requirements(),
            baseline.protocol(),
            baseline.acceptance(),
            baseline.createdBy(),
            baseline.createdAt()));
  }

  public List<Baseline> baselines(String rootId) {
    return baselines
        .selectList(
            Wrappers.<BaselineDO>lambdaQuery()
                .eq(BaselineDO::getRootId, rootId)
                .orderByDesc(BaselineDO::getRevision))
        .stream()
        .map(this::baseline)
        .toList();
  }

  public List<Confirmation> confirmations(String baselineId) {
    return confirmations
        .selectList(
            Wrappers.<ConfirmationDO>lambdaQuery().eq(ConfirmationDO::getBaselineId, baselineId))
        .stream()
        .map(
            row ->
                new Confirmation(
                    row.getId(), row.getBaselineId(), row.getUserId(), row.getConfirmedAt()))
        .toList();
  }

  public void confirm(Confirmation value) {
    confirmations.insert(
        new ConfirmationDO(value.id(), value.baselineId(), value.userId(), value.confirmedAt()));
  }

  private Delivery delivery(DeliveryDO row) {
    return new Delivery(
        row.getId(),
        row.getLinkId(),
        row.getRevision(),
        row.getSummary(),
        row.getCommitSha(),
        row.getTestReport(),
        row.getState(),
        row.getReviewNote(),
        row.getReviewedBy(),
        row.getReviewedAt(),
        row.getCreatedBy(),
        row.getCreatedAt());
  }

  public List<Delivery> deliveries(String rootId) {
    return deliveries.forRoot(rootId).stream().map(this::delivery).toList();
  }

  public Optional<Delivery> delivery(String id) {
    return Optional.ofNullable(deliveries.selectById(id)).map(this::delivery);
  }

  public void insertDelivery(Delivery value) {
    deliveries.insert(
        new DeliveryDO(
            value.id(),
            value.linkId(),
            value.revision(),
            value.summary(),
            value.commitSha(),
            value.testReport(),
            value.state(),
            value.reviewNote(),
            value.reviewedBy(),
            value.reviewedAt(),
            value.createdBy(),
            value.createdAt()));
  }

  public void reviewDelivery(
      String id, String state, String note, String userId, String timestamp) {
    deliveries.update(
        null,
        Wrappers.<DeliveryDO>lambdaUpdate()
            .eq(DeliveryDO::getId, id)
            .set(DeliveryDO::getState, state)
            .set(DeliveryDO::getReviewNote, note)
            .set(DeliveryDO::getReviewedBy, userId)
            .set(DeliveryDO::getReviewedAt, timestamp));
  }

  public List<Event> events(String rootId, long before) {
    return rooms.events(rootId, before);
  }

  public void event(String rootId, String actorId, String detail, String timestamp) {
    rooms.event(rootId, actorId, detail, timestamp);
  }

  public void notice(
      String rootId,
      String userId,
      String detail,
      String timestamp,
      NoticeKind kind,
      String linkId) {
    notices.insert(
        new NoticeDO(
            UUID.randomUUID().toString(),
            rootId,
            userId,
            detail,
            timestamp,
            null,
            kind.name(),
            linkId));
  }

  public List<Notice> notices(String workspaceId, String userId) {
    return rooms.notices(workspaceId, userId);
  }

  public void readNotice(String id, String userId, String timestamp) {
    notices.update(
        null,
        Wrappers.<NoticeDO>lambdaUpdate()
            .eq(NoticeDO::getId, id)
            .eq(NoticeDO::getUserId, userId)
            .set(NoticeDO::getReadAt, timestamp));
  }
}
