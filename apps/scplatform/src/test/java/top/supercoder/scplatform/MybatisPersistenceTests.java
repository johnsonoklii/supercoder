package top.supercoder.scplatform;

import static org.assertj.core.api.Assertions.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import top.supercoder.scplatform.collaboration.domain.Collaboration.*;
import top.supercoder.scplatform.collaboration.domain.CollaborationRepository;
import top.supercoder.scplatform.identity.domain.User;
import top.supercoder.scplatform.identity.domain.UserRepository;
import top.supercoder.scplatform.shared.domain.BusinessException;
import top.supercoder.scplatform.task.domain.Issue;
import top.supercoder.scplatform.task.domain.Issue.Status;
import top.supercoder.scplatform.task.domain.TaskRepository;
import top.supercoder.scplatform.task.domain.TaskRepository.Message;

@SpringBootTest(
    properties = {
      "spring.datasource.url=${TEST_DATABASE_URL:jdbc:h2:mem:mybatis;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1}",
      "spring.datasource.username=${TEST_DATABASE_USERNAME:sa}",
      "spring.datasource.password=${TEST_DATABASE_PASSWORD:}"
    })
@Transactional
class MybatisPersistenceTests {
  @Autowired UserRepository users;
  @Autowired CollaborationRepository collaboration;
  @Autowired TaskRepository tasks;

  private String userId;
  private String workspaceId;
  private String projectId;

  @BeforeEach
  void createProjectFixture() {
    userId = UUID.randomUUID().toString();
    workspaceId = UUID.randomUUID().toString();
    projectId = UUID.randomUUID().toString();
    String timestamp = Instant.now().toString();
    users.save(
        new User(
            userId,
            userId + "@example.com",
            "Repository User",
            "unused-in-repository-test",
            timestamp));
    collaboration.createWorkspace(
        new Workspace(workspaceId, "Repository Workspace", userId, timestamp, Role.ADMIN));
    collaboration.createProject(
        new Project(
            projectId,
            workspaceId,
            "Repository Project",
            "TEST",
            "",
            "",
            "main",
            0,
            false,
            timestamp,
            Role.ADMIN,
            0),
        userId);
  }

  @Test
  void optimisticPluginRejectsStaleWritesWithoutOverwritingStoredTask() {
    Issue original = createIssue();
    Issue next = edit(original, userId);
    tasks.update(next);
    assertThat(tasks.find(original.id()).orElseThrow().version()).isEqualTo(1);

    assertThatThrownBy(() -> tasks.update(next)).isInstanceOf(BusinessException.class);
    assertThat(tasks.find(original.id()).orElseThrow().version()).isEqualTo(1);
    assertThat(tasks.find(original.id()).orElseThrow().status()).isEqualTo(Status.IN_PROGRESS);
  }

  @Test
  void reopeningClearsNullableFieldsAndArchivingRetainsHistory() {
    Issue original = createIssue();
    tasks.accept(original.id(), userId, "Accepted", Instant.now().toString());
    Issue accepted = tasks.find(original.id()).orElseThrow();
    assertThat(accepted.acceptedBy()).isEqualTo(userId);
    assertThat(accepted.acceptanceNote()).isEqualTo("Accepted");
    assertThat(accepted.acceptedAt()).isNotNull();

    tasks.update(edit(accepted, null));
    Issue reopened = tasks.find(original.id()).orElseThrow();
    assertThat(reopened.assigneeId()).isNull();
    assertThat(reopened.acceptedBy()).isNull();
    assertThat(reopened.acceptanceNote()).isNull();
    assertThat(reopened.acceptedAt()).isNull();
    assertThat(reopened.version()).isEqualTo(2);

    String clientId = UUID.randomUUID().toString();
    tasks.send(original.id(), userId, clientId, "Preserved discussion", Instant.now().toString());
    tasks.archive(original.id(), Instant.now().toString());
    assertThat(tasks.find(original.id())).isEmpty();
    assertThat(tasks.list(projectId)).isEmpty();
    assertThat(tasks.message(original.id(), clientId)).isPresent();
    assertThat(collaboration.project(projectId, userId).orElseThrow().taskCount()).isZero();
  }

  @Test
  void cursorPaginationPreservesOrderLimitsAndTaskIsolation() {
    Issue issue = createIssue();
    List<Long> ids = new ArrayList<>();
    for (int index = 0; index < 6; index++) {
      String clientId = UUID.randomUUID().toString();
      tasks.send(issue.id(), userId, clientId, "Message " + index, Instant.now().toString());
      ids.add(tasks.message(issue.id(), clientId).orElseThrow().id());
    }
    Issue other = createIssue();
    tasks.send(
        other.id(), userId, UUID.randomUUID().toString(), "Other task", Instant.now().toString());

    assertThat(tasks.messages(issue.id(), 0, 0, 2))
        .extracting(Message::id)
        .containsExactly(ids.get(4), ids.get(5));
    assertThat(tasks.messages(issue.id(), ids.get(4), 0, 2))
        .extracting(Message::id)
        .containsExactly(ids.get(2), ids.get(3));
    assertThat(tasks.messages(issue.id(), 0, ids.get(1), 2))
        .extracting(Message::id)
        .containsExactly(ids.get(2), ids.get(3));
    assertThat(tasks.messages(issue.id(), 0, ids.get(5), 2)).isEmpty();
    assertThat(tasks.messages(issue.id(), 0, 0, 2))
        .allSatisfy(message -> assertThat(message.authorName()).isEqualTo("Repository User"));
  }

  @Test
  void compoundMembershipUpdatesAndRemovalRemainScopedToWorkspace() {
    String memberId = UUID.randomUUID().toString();
    users.save(
        new User(
            memberId,
            memberId + "@example.com",
            "Member",
            "unused-in-repository-test",
            Instant.now().toString()));
    collaboration.saveWorkspaceMember(workspaceId, memberId, Role.MEMBER);
    collaboration.saveWorkspaceMember(workspaceId, memberId, Role.ADMIN);
    collaboration.saveProjectMember(projectId, memberId, Role.MEMBER);
    collaboration.saveProjectMember(projectId, memberId, Role.ADMIN);
    assertThat(collaboration.workspace(workspaceId, memberId).orElseThrow().role())
        .isEqualTo(Role.ADMIN);
    assertThat(collaboration.project(projectId, memberId).orElseThrow().role())
        .isEqualTo(Role.ADMIN);
    assertThat(collaboration.workspaceMembers(workspaceId)).hasSize(2);
    assertThat(collaboration.projectMembers(projectId)).hasSize(2);

    String otherWorkspace = UUID.randomUUID().toString();
    collaboration.createWorkspace(
        new Workspace(
            otherWorkspace, "Other Workspace", memberId, Instant.now().toString(), Role.ADMIN));
    collaboration.removeWorkspaceMember(workspaceId, memberId);
    assertThat(collaboration.workspace(workspaceId, memberId)).isEmpty();
    assertThat(collaboration.project(projectId, memberId)).isEmpty();
    assertThat(collaboration.workspace(otherWorkspace, memberId)).isPresent();
  }

  private Issue createIssue() {
    String timestamp = Instant.now().toString();
    Issue issue =
        new Issue(
            UUID.randomUUID().toString(),
            projectId,
            tasks.nextNumber(projectId),
            null,
            "Task",
            "Description",
            "Acceptance",
            Status.READY,
            userId,
            "feature/test",
            userId,
            null,
            null,
            null,
            false,
            0,
            timestamp,
            timestamp);
    tasks.create(issue);
    return issue;
  }

  private Issue edit(Issue previous, String assigneeId) {
    return new Issue(
        previous.id(),
        previous.projectId(),
        previous.number(),
        previous.parentId(),
        "Updated task",
        previous.description(),
        previous.acceptance(),
        Status.IN_PROGRESS,
        assigneeId,
        previous.branch(),
        previous.createdBy(),
        null,
        null,
        null,
        false,
        previous.version() + 1,
        previous.createdAt(),
        Instant.now().toString());
  }
}
