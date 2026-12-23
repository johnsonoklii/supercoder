package top.supercoder.scplatform.collaboration.domain;

import java.time.Instant;
import java.util.Locale;
import top.supercoder.scplatform.shared.domain.*;

public final class Collaboration {
  private Collaboration() {}

  public enum Role {
    ADMIN,
    MEMBER
  }

  public record Workspace(String id, String name, String createdBy, String createdAt, Role role) {}

  public record Project(
      String id,
      String workspaceId,
      String name,
      String projectKey,
      String description,
      String repositoryUrl,
      String defaultBranch,
      long issueCounter,
      boolean archived,
      String createdAt,
      Role role,
      long taskCount) {}

  public record Member(String id, String email, String displayName, Role role) {}

  public record Invitation(
      String id,
      String workspaceId,
      String workspaceName,
      String email,
      String tokenHash,
      String createdBy,
      String expiresAt,
      String createdAt,
      String acceptedAt,
      boolean revoked) {
    public void requireUsable(String userEmail) {
      if (!email.equals(userEmail)) throw BusinessException.forbidden();
      if (revoked || acceptedAt != null || !Instant.parse(expiresAt).isAfter(Instant.now())) {
        throw BusinessException.conflict("邀请已失效，请联系管理员重新邀请");
      }
    }
  }

  public static String projectKey(String value) {
    String key = Fields.text(value, "项目标识", 12, true).toUpperCase(Locale.ROOT);
    if (!key.matches("[A-Z][A-Z0-9]{1,11}"))
      throw BusinessException.invalid("项目标识为 2–12 位大写字母或数字，以字母开头");
    return key;
  }

  public static String repositoryUrl(String value) {
    String url = Fields.text(value, "仓库地址", 500, false);
    if (!url.isEmpty() && !url.matches("^(https://|git@)[^\\s]+$"))
      throw BusinessException.invalid("仓库地址使用 HTTPS 或 git@ 格式");
    return url;
  }

  public static void requireAnotherAdmin(Role previous, Role next, long administratorCount) {
    if (previous == Role.ADMIN && next != Role.ADMIN && administratorCount <= 1) {
      throw BusinessException.conflict("至少保留一名管理员");
    }
  }
}
