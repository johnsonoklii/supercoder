package top.supercoder.scplatform.task.infrastructure;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import top.supercoder.scplatform.shared.domain.BusinessException;
import top.supercoder.scplatform.task.domain.Issue;
import top.supercoder.scplatform.task.domain.Issue.Status;
import top.supercoder.scplatform.task.domain.PersonalTask;
import top.supercoder.scplatform.task.domain.TaskRepository;
import top.supercoder.scplatform.task.infrastructure.data.IssueDO;
import top.supercoder.scplatform.task.infrastructure.data.IssueMemberDO;
import top.supercoder.scplatform.task.infrastructure.data.MessageDO;
import top.supercoder.scplatform.task.infrastructure.mapper.IssueMapper;
import top.supercoder.scplatform.task.infrastructure.mapper.IssueMemberMapper;
import top.supercoder.scplatform.task.infrastructure.mapper.MessageMapper;

@Repository
public class MybatisTaskRepository implements TaskRepository {
  public void createCoordinationRoom(String issueId, String workspaceId) {
    issues.insertCoordinationRoom(issueId, workspaceId);
  }

  public boolean hasOpenCoordinationLinks(String issueId) {
    return issues.countOpenCoordinationLinks(issueId) > 0;
  }

  public boolean hasUnalignedCoordinationLinks(String issueId) {
    return issues.countUnalignedCoordinationLinks(issueId) > 0;
  }

  private final IssueMapper issues;
  private final MessageMapper messages;
  private final IssueMemberMapper members;

  public MybatisTaskRepository(
      IssueMapper issues, MessageMapper messages, IssueMemberMapper members) {
    this.issues = issues;
    this.messages = messages;
    this.members = members;
  }

  public List<Issue> visibleList(
      String projectId, String userId, boolean projectAdmin, Scope scope) {
    return issues.findVisible(projectId, userId, projectAdmin, scope).stream()
        .map(this::toDomain)
        .toList();
  }

  public List<PersonalTask> personalList(
      String workspaceId, String userId, PersonalTask.Query query) {
    return issues.findPersonal(workspaceId, userId, query);
  }

  public boolean isMember(String rootIssueId, String userId) {
    return members.countMember(rootIssueId, userId) > 0;
  }

  public List<TaskMember> members(String rootIssueId) {
    return members.findMembers(rootIssueId);
  }

  public void addMember(String rootIssueId, String projectId, String userId, String timestamp) {
    if (!isMember(rootIssueId, userId))
      members.insert(new IssueMemberDO(null, rootIssueId, projectId, userId, timestamp));
  }

  public void removeMember(String rootIssueId, String userId) {
    members.deleteMember(rootIssueId, userId);
  }

  public boolean hasFamilyAssignment(String rootIssueId, String userId) {
    return issues.countFamilyAssignments(rootIssueId, userId) > 0;
  }

  public Optional<Issue> find(String id) {
    return Optional.ofNullable(issues.selectOne(activeIssues().eq(IssueDO::getId, id)))
        .map(this::toDomain);
  }

  public Optional<Issue> findIncludingArchived(String id) {
    return Optional.ofNullable(issues.selectById(id)).map(this::toDomain);
  }

  public void archiveDetails(String id, String userId, String reason, String timestamp) {
    issues.archiveDetails(id, userId, reason, timestamp);
  }

  public void restore(String id, String assigneeId, String timestamp) {
    issues.restore(id, assigneeId, timestamp);
  }

  public Optional<Message> messageById(String issueId, long messageId) {
    return Optional.ofNullable(messages.findById(issueId, messageId));
  }

  public List<Issue> list(String projectId) {
    return issues
        .selectList(
            activeIssues().eq(IssueDO::getProjectId, projectId).orderByAsc(IssueDO::getNumber))
        .stream()
        .map(this::toDomain)
        .toList();
  }

  public long nextNumber(String projectId) {
    issues.incrementProjectCounter(projectId);
    return issues.selectProjectCounter(projectId);
  }

  public void create(Issue issue) {
    issues.insert(toData(issue));
  }

  public void update(Issue issue) {
    IssueDO row = toData(issue);
    row.setVersion(issue.version() - 1);
    if (issues.updateById(row) == 0) throw BusinessException.conflict("任务已被其他成员更新，请刷新后重试");
  }

  public void accept(String id, String userId, String note, String timestamp) {
    issues.update(
        Wrappers.<IssueDO>lambdaUpdate()
            .eq(IssueDO::getId, id)
            .set(IssueDO::getStatus, Status.DONE.name())
            .set(IssueDO::getAcceptedBy, userId)
            .set(IssueDO::getAcceptedAt, timestamp)
            .set(IssueDO::getAcceptanceNote, note)
            .set(IssueDO::getUpdatedAt, timestamp)
            .setSql("version = version + 1"));
  }

  public void archive(String id, String timestamp) {
    issues.update(
        Wrappers.<IssueDO>lambdaUpdate()
            .eq(IssueDO::getId, id)
            .set(IssueDO::getArchived, true)
            .set(IssueDO::getUpdatedAt, timestamp)
            .setSql("version = version + 1"));
  }

  public long children(String parentId) {
    return issues.selectCount(activeIssues().eq(IssueDO::getParentId, parentId));
  }

  public long incompleteChildren(String parentId) {
    return issues.selectCount(
        activeIssues()
            .eq(IssueDO::getParentId, parentId)
            .ne(IssueDO::getStatus, Status.DONE.name()));
  }

  public List<Message> messages(String issueId, long before, long after, int limit) {
    Page<Message> page = new Page<>(1, Math.clamp(limit, 1, 100), false);
    List<Message> result = new ArrayList<>(messages.findPage(page, issueId, before, after));
    if (after <= 0) Collections.reverse(result);
    return result;
  }

  public Optional<Message> message(String issueId, String clientId) {
    return Optional.ofNullable(messages.findByClientId(issueId, clientId));
  }

  public void send(
      String issueId, String authorId, String clientId, String body, String timestamp) {
    messages.insert(new MessageDO(null, issueId, authorId, clientId, body, timestamp));
  }

  private LambdaQueryWrapper<IssueDO> activeIssues() {
    return Wrappers.<IssueDO>lambdaQuery().eq(IssueDO::getArchived, false);
  }

  private IssueDO toData(Issue issue) {
    return new IssueDO(
        issue.id(),
        issue.projectId(),
        issue.number(),
        issue.parentId(),
        issue.title(),
        issue.description(),
        issue.acceptance(),
        issue.status().name(),
        issue.assigneeId(),
        issue.branch(),
        issue.createdBy(),
        issue.acceptedBy(),
        issue.acceptanceNote(),
        issue.acceptedAt(),
        issue.archived(),
        issue.version(),
        issue.createdAt(),
        issue.updatedAt(),
        issue.kind().name());
  }

  private Issue toDomain(IssueDO row) {
    return new Issue(
        row.getId(),
        row.getProjectId(),
        row.getNumber(),
        row.getParentId(),
        row.getTitle(),
        row.getDescription(),
        row.getAcceptance(),
        Status.valueOf(row.getStatus()),
        row.getAssigneeId(),
        row.getBranch(),
        row.getCreatedBy(),
        row.getAcceptedBy(),
        row.getAcceptanceNote(),
        row.getAcceptedAt(),
        row.getArchived(),
        row.getVersion(),
        row.getCreatedAt(),
        row.getUpdatedAt(),
        Issue.Kind.valueOf(row.getKind()));
  }
}
