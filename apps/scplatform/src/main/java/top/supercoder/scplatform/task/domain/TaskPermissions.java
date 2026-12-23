package top.supercoder.scplatform.task.domain;

import java.util.Objects;
import top.supercoder.scplatform.shared.domain.BusinessException;

public record TaskPermissions(
    Issue issue, Issue root, String userId, boolean projectAdmin, boolean participant) {

  public boolean canRead() {
    return projectAdmin || participant;
  }

  public boolean canManageMembers() {
    return projectAdmin
        || userId.equals(root.assigneeId())
        || (root.assigneeId() == null && userId.equals(root.createdBy()));
  }

  public boolean canAssign() {
    return canManageMembers() || userId.equals(issue.assigneeId());
  }

  public void requireRead() {
    if (!canRead()) throw BusinessException.forbidden();
  }

  public void requireManageMembers() {
    requireRead();
    if (!canManageMembers()) throw BusinessException.forbidden();
  }

  public void requireAssignmentChange(String nextAssigneeId) {
    if (!Objects.equals(issue.assigneeId(), nextAssigneeId) && !canAssign())
      throw BusinessException.forbidden();
  }
}
