package top.supercoder.scplatform.coordination.domain;

import java.util.List;
import java.util.Optional;
import top.supercoder.scplatform.coordination.domain.Coordination.*;

public interface CoordinationRepository {
  Optional<Room> room(String id);

  void updateRoom(Room room);

  List<Summary> rooms(String workspaceId, String userId);

  List<Invitation> invitations(String workspaceId, String userId);

  boolean canRead(String rootId, String userId);

  Optional<Target> target(String workspaceId, String projectKey, String ownerEmail);

  List<Member> managers(String rootId);

  List<Member> participants(String rootId);

  List<Link> links(String rootId);

  Optional<Link> link(String id);

  Optional<Link> childLink(String childId);

  boolean eligibleOwner(Link link);

  boolean childAccessible(String childId, String userId);

  void insertLink(Link link);

  void updateLink(Link link);

  void insertBaseline(Baseline baseline);

  List<Baseline> baselines(String rootId);

  List<Confirmation> confirmations(String baselineId);

  void confirm(Confirmation confirmation);

  List<Delivery> deliveries(String rootId);

  Optional<Delivery> delivery(String id);

  void insertDelivery(Delivery delivery);

  void reviewDelivery(String id, String state, String note, String userId, String timestamp);

  List<Event> events(String rootId, long before);

  void event(String rootId, String actorId, String detail, String timestamp);

  void notice(
      String rootId,
      String userId,
      String detail,
      String timestamp,
      NoticeKind kind,
      String linkId);

  List<Notice> notices(String workspaceId, String userId);

  void readNotice(String id, String userId, String timestamp);

  void readAllNotices(String userId, String timestamp);
}
