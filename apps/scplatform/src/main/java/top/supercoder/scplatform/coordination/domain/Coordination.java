package top.supercoder.scplatform.coordination.domain;

import java.util.List;
import top.supercoder.scplatform.shared.domain.BusinessException;

public final class Coordination {
  private Coordination() {}

  public record Room(String issueId, String workspaceId, long revision, long publishedRevision) {}

  public record Link(
      String id,
      String rootId,
      String targetProjectId,
      String ownerId,
      String title,
      String brief,
      String state,
      String childId,
      long adoptedRevision,
      String createdBy,
      String createdAt) {
    public void requirePending() {
      if (!state.equals("PENDING")) throw BusinessException.conflict("协作邀请已处理，请刷新后查看");
    }

    public void requireAccepted() {
      if (!state.equals("ACCEPTED")) throw BusinessException.conflict("请先接受协作邀请");
    }

    public void requireAdopted(long revision) {
      requireAccepted();
      if (revision == 0 || adoptedRevision != revision)
        throw BusinessException.conflict("请先采用最新已确认方案，再提交交付");
    }
  }

  public record Baseline(
      String id,
      String rootId,
      long revision,
      String requirements,
      String protocol,
      String acceptance,
      String createdBy,
      String createdAt) {}

  public record Confirmation(String id, String baselineId, String userId, String confirmedAt) {}

  public record Delivery(
      String id,
      String linkId,
      long revision,
      String summary,
      String commitSha,
      String testReport,
      String state,
      String reviewNote,
      String reviewedBy,
      String reviewedAt,
      String createdBy,
      String createdAt) {}

  public record Event(long id, String actorName, String detail, String createdAt) {}

  public record Target(String id, String name, String projectKey, String ownerId) {}

  public record Invitation(
      String id,
      String rootId,
      String rootTitle,
      String projectName,
      String title,
      String brief,
      String createdAt) {}

  public record Member(String id, String displayName) {}

  public enum NoticeKind {
    ACTIVITY,
    INVITATION,
    BASELINE,
    DELIVERY,
    CHANGES_REQUESTED
  }

  public record Notice(
      String id,
      String rootId,
      String workspaceId,
      String title,
      String detail,
      String createdAt,
      String readAt,
      NoticeKind kind,
      String linkId,
      boolean canOpenRoom) {}

  public record Summary(
      String id,
      String workspaceId,
      String projectName,
      String projectKey,
      long number,
      String title,
      String status,
      long publishedRevision) {}

  public static void requireRevision(long expected, long current) {
    if (expected != current) throw BusinessException.conflict("协作方案已更新，请刷新后核对再操作");
  }

  public static void requireCompleteConfirmations(List<String> required, List<String> confirmed) {
    if (!confirmed.containsAll(required)) throw BusinessException.conflict("仍有负责人未确认当前方案");
  }
}
