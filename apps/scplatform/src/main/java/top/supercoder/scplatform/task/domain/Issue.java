package top.supercoder.scplatform.task.domain;

import top.supercoder.scplatform.shared.domain.BusinessException;

public record Issue(
    String id,
    String projectId,
    long number,
    String parentId,
    String title,
    String description,
    String acceptance,
    Status status,
    String assigneeId,
    String branch,
    String createdBy,
    String acceptedBy,
    String acceptanceNote,
    String acceptedAt,
    boolean archived,
    long version,
    String createdAt,
    String updatedAt,
    Kind kind) {
  public enum Kind {
    DEVELOPMENT,
    COORDINATION
  }

  public Issue(
      String id,
      String projectId,
      long number,
      String parentId,
      String title,
      String description,
      String acceptance,
      Status status,
      String assigneeId,
      String branch,
      String createdBy,
      String acceptedBy,
      String acceptanceNote,
      String acceptedAt,
      boolean archived,
      long version,
      String createdAt,
      String updatedAt) {
    this(
        id,
        projectId,
        number,
        parentId,
        title,
        description,
        acceptance,
        status,
        assigneeId,
        branch,
        createdBy,
        acceptedBy,
        acceptanceNote,
        acceptedAt,
        archived,
        version,
        createdAt,
        updatedAt,
        Kind.DEVELOPMENT);
  }

  public enum Status {
    BACKLOG,
    READY,
    IN_PROGRESS,
    IN_REVIEW,
    DONE
  }

  public void requireVersion(long expectedVersion) {
    if (version != expectedVersion) throw BusinessException.conflict("任务已被其他成员更新，请刷新后重试；你的填写内容会保留");
  }

  public void requireCoordinationUpdate(
      Status nextStatus, String nextAssignee, boolean participating, boolean unaligned) {
    if (participating && !java.util.Objects.equals(assigneeId, nextAssignee))
      throw BusinessException.conflict("该任务正在参与跨项目协作，请先处理协作关系再转交负责人");
    if (unaligned
        && (nextStatus == Status.IN_PROGRESS
            || nextStatus == Status.IN_REVIEW
            || nextStatus == Status.DONE)) throw BusinessException.conflict("请先确认并采用主任务方案，再推进开发状态");
  }

  public void requireCoordinationArchiveAllowed(boolean participating) {
    if (participating) throw BusinessException.conflict("请先完成主任务验收，或取消协作关系，再归档任务");
  }

  public void requireLegacyChildrenAllowed(boolean participating) {
    if (participating) throw BusinessException.conflict("跨项目开发子任务不能再创建旧式共享成员子任务");
  }

  public void requireOpenParent() {
    if (status == Status.DONE) throw BusinessException.conflict("父任务已完成，请先重新打开父任务");
  }

  public void requireValidParent(String childProjectId) {
    if (kind == Kind.COORDINATION) throw BusinessException.invalid("协调任务请通过跨项目协作邀请创建独立开发任务");
    if (!projectId.equals(childProjectId) || parentId != null)
      throw BusinessException.invalid("仅支持同一项目内一层子任务");
    requireOpenParent();
  }

  public void requireAcceptable(long children, long incompleteChildren) {
    if (parentId != null || children == 0) throw BusinessException.invalid("该任务没有需要验收的子任务");
    if (status == Status.DONE) throw BusinessException.conflict("父任务已经完成验收");
    if (incompleteChildren > 0) throw BusinessException.conflict("所有子任务完成后才能验收父任务");
  }

  public void requireDirectCompletionAllowed(Status next, long children) {
    if (next == Status.DONE && kind == Kind.COORDINATION)
      throw BusinessException.conflict("协调任务请在协作工作区完成整体验收");
    if (next == Status.DONE && children > 0) throw BusinessException.conflict("请通过“验收完成”操作完成父任务");
  }

  public void requireRestorable(Issue parent) {
    if (!archived) throw BusinessException.conflict("任务未归档或已恢复");
    if (parent == null) return;
    if (parent.archived()) throw BusinessException.conflict("请先恢复父任务");
    if (parent.status() == Status.DONE && status != Status.DONE)
      throw BusinessException.conflict("父任务已验收，请先重新打开父任务");
  }
}
