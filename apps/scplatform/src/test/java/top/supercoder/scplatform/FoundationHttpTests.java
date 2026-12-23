package top.supercoder.scplatform;

import static org.assertj.core.api.Assertions.*;

import java.net.*;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "spring.datasource.url=${TEST_DATABASE_URL:jdbc:h2:mem:http;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1}",
      "spring.datasource.username=${TEST_DATABASE_USERNAME:sa}",
      "spring.datasource.password=${TEST_DATABASE_PASSWORD:}"
    })
class FoundationHttpTests {
  @Value("${local.server.port}")
  int port;

  @Autowired ObjectMapper json;
  @Autowired JdbcTemplate jdbc;

  @Test
  void authenticationUsesSessionCsrfAndLogout() throws Exception {
    Client anonymous = new Client();
    anonymous.call("GET", "/auth/me", null, 401);
    anonymous.raw("POST", "/workspaces", Map.of("name", "Forbidden"), false, 403);
    String email = UUID.randomUUID() + "@example.com";
    Client user = new Client();
    user.call(
        "POST",
        "/auth/register",
        Map.of("email", email, "password", "short", "displayName", "Alice"),
        400);
    user.call(
        "POST",
        "/auth/register",
        Map.of("email", email, "password", "SecurePass123!", "displayName", "Alice"),
        201);
    user.call("GET", "/auth/me", null, 200);
    anonymous.call(
        "POST",
        "/auth/register",
        Map.of("email", email, "password", "SecurePass123!", "displayName", "Duplicate"),
        409);
    user.call("POST", "/auth/logout", null, 204);
    user.call("GET", "/auth/me", null, 401);
    user.call("POST", "/auth/login", Map.of("email", email, "password", "wrong-password"), 401);
    user.call("POST", "/auth/login", Map.of("email", email, "password", "SecurePass123!"), 200);
    assertThat(user.call("GET", "/auth/me", null, 200).get("email").asText()).isEqualTo(email);
  }

  @Test
  void workspaceInvitationDoesNotGrantProjectAccess() throws Exception {
    Client alice = registered("Alice");
    Client bob = registered("Bob");
    String space = id(alice.call("POST", "/workspaces", Map.of("name", "Product Team"), 200));
    String project =
        id(alice.call("POST", "/workspaces/" + space + "/projects", projectInput("WEB"), 200));
    bob.call("GET", "/workspaces/" + space + "/members", null, 403);
    bob.call("GET", "/projects/" + project, null, 403);
    JsonNode invitation =
        alice.call(
            "POST", "/workspaces/" + space + "/invitations", Map.of("email", bob.email), 200);
    String invitationId = id(invitation);
    String token = invitation.get("token").asText();
    alice.call("GET", "/invitations/preview/" + token, null, 403);
    bob.call("GET", "/invitations/preview/" + token, null, 200);
    bob.call("POST", "/invitations/" + invitationId + "/accept", null, 200);
    bob.call("POST", "/invitations/" + invitationId + "/accept", null, 409);
    assertThat(bob.call("GET", "/workspaces/" + space + "/projects", null, 200).size()).isZero();
    bob.call("GET", "/projects/" + project + "/issues", null, 403);
    bob.call(
        "POST", "/workspaces/" + space + "/invitations", Map.of("email", "third@example.com"), 403);
    alice.call(
        "POST",
        "/projects/" + project + "/members",
        Map.of("userId", bob.id, "role", "MEMBER"),
        200);
    bob.call("GET", "/projects/" + project + "/issues", null, 200);
    bob.call("PATCH", "/projects/" + project, projectInput("WEB"), 403);
    alice.call("DELETE", "/workspaces/" + space + "/members/" + alice.id, null, 409);
    alice.call(
        "PATCH", "/projects/" + project + "/members/" + alice.id, Map.of("role", "MEMBER"), 409);
    alice.call(
        "PATCH", "/workspaces/" + space + "/members/" + alice.id, Map.of("role", "MEMBER"), 409);
  }

  @Test
  void issueHierarchyVersionAcceptanceAndSharedDiscussion() throws Exception {
    Client alice = registered("Alice");
    Client bob = registered("Bob");
    String space = id(alice.call("POST", "/workspaces", Map.of("name", "Development"), 200));
    String project =
        id(alice.call("POST", "/workspaces/" + space + "/projects", projectInput("APP"), 200));
    JsonNode invitation =
        alice.call(
            "POST", "/workspaces/" + space + "/invitations", Map.of("email", bob.email), 200);
    bob.call("POST", "/invitations/" + id(invitation) + "/accept", null, 200);
    alice.call(
        "POST",
        "/projects/" + project + "/members",
        Map.of("userId", bob.id, "role", "MEMBER"),
        200);
    JsonNode parent =
        alice.call(
            "POST",
            "/projects/" + project + "/issues",
            issueInput("Parent", null, alice.id, "READY", 0),
            200);
    String parentId = id(parent);
    alice.call("POST", "/issues/" + parentId + "/members", Map.of("userId", bob.id), 200);
    JsonNode child =
        bob.call(
            "POST",
            "/projects/" + project + "/issues",
            issueInput("Child", parentId, bob.id, "IN_PROGRESS", 0),
            200);
    String childId = id(child);
    bob.call(
        "POST",
        "/projects/" + project + "/issues",
        issueInput("Grandchild", childId, bob.id, "READY", 0),
        400);
    String other =
        id(alice.call("POST", "/workspaces/" + space + "/projects", projectInput("OTHER"), 200));
    alice.call(
        "POST",
        "/projects/" + other + "/issues",
        issueInput("Wrong parent", parentId, alice.id, "READY", 0),
        400);
    alice.call(
        "PATCH", "/issues/" + parentId, issueInput("Parent", null, alice.id, "DONE", 0), 409);
    alice.call(
        "POST", "/issues/" + parentId + "/accept", Map.of("version", 0, "note", "Not ready"), 409);
    alice.call("DELETE", "/projects/" + project + "/members/" + bob.id, null, 409);
    String clientId = UUID.randomUUID().toString();
    JsonNode message =
        alice.call(
            "POST",
            "/issues/" + childId + "/messages",
            Map.of("body", "Shared design context", "clientMessageId", clientId),
            200);
    JsonNode duplicate =
        alice.call(
            "POST",
            "/issues/" + childId + "/messages",
            Map.of("body", "Shared design context", "clientMessageId", clientId),
            200);
    assertThat(duplicate.get("id")).isEqualTo(message.get("id"));
    assertThat(
            bob.call("GET", "/issues/" + childId + "/messages", null, 200)
                .get(0)
                .get("body")
                .asText())
        .isEqualTo("Shared design context");
    bob.call(
        "POST",
        "/issues/" + childId + "/messages",
        Map.of("body", "Impersonation", "clientMessageId", clientId),
        409);
    bob.call(
        "PATCH",
        "/issues/" + childId,
        issueInput("Child finished", parentId, bob.id, "DONE", 0),
        200);
    alice.call(
        "PATCH",
        "/issues/" + childId,
        issueInput("Stale overwrite", parentId, bob.id, "READY", 0),
        409);
    bob.call(
        "POST", "/issues/" + parentId + "/accept", Map.of("version", 0, "note", "Not owner"), 403);
    JsonNode accepted =
        alice.call(
            "POST",
            "/issues/" + parentId + "/accept",
            Map.of("version", 0, "note", "Verified integration"),
            200);
    assertThat(accepted.get("acceptedBy").asText()).isEqualTo(alice.id);
    bob.call(
        "PATCH",
        "/issues/" + childId,
        issueInput("Cannot reopen", parentId, bob.id, "READY", 1),
        409);
    alice.call("DELETE", "/issues/" + parentId + "?version=1", null, 409);
    alice.call(
        "PATCH",
        "/issues/" + parentId,
        issueInput("Parent reopened", null, alice.id, "IN_PROGRESS", 1),
        200);
    bob.call("DELETE", "/issues/" + childId + "?version=1", null, 200);
    alice.call("DELETE", "/issues/" + parentId + "?version=2", null, 200);
    alice.call("DELETE", "/projects/" + project, null, 200);
  }

  @Test
  void expiredAndRevokedInvitationsCannotBeAccepted() throws Exception {
    Client alice = registered("Alice");
    Client bob = registered("Bob");
    String space = id(alice.call("POST", "/workspaces", Map.of("name", "Team"), 200));
    String expired =
        id(
            alice.call(
                "POST", "/workspaces/" + space + "/invitations", Map.of("email", bob.email), 200));
    jdbc.update("update invitations set expires_at=? where id=?", "2000-01-01T00:00:00Z", expired);
    bob.call("POST", "/invitations/" + expired + "/accept", null, 409);
    String revoked =
        id(
            alice.call(
                "POST", "/workspaces/" + space + "/invitations", Map.of("email", bob.email), 200));
    alice.call("DELETE", "/workspaces/" + space + "/invitations/" + revoked, null, 200);
    bob.call("POST", "/invitations/" + revoked + "/accept", null, 409);
  }

  @Test
  void concurrentNumberAllocationAndVersionChecksAreAtomic() throws Exception {
    Client alice = registered("Concurrency");
    String space = id(alice.call("POST", "/workspaces", Map.of("name", "Concurrent Team"), 200));
    String project =
        id(alice.call("POST", "/workspaces/" + space + "/projects", projectInput("SYNC"), 200));
    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
      List<Future<JsonNode>> created = new ArrayList<>();
      for (int index = 0; index < 8; index++) {
        int task = index;
        created.add(
            executor.submit(
                () ->
                    alice.call(
                        "POST",
                        "/projects/" + project + "/issues",
                        issueInput("Task " + task, null, alice.id, "READY", 0),
                        200)));
      }
      Set<Long> numbers = new HashSet<>();
      for (Future<JsonNode> result : created) numbers.add(result.get().get("number").asLong());
      assertThat(numbers).containsExactlyInAnyOrder(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L);
      String issue = id(created.getFirst().get());
      Callable<Integer> edit =
          () ->
              alice.status(
                  "PATCH",
                  "/issues/" + issue,
                  issueInput("Edited", null, alice.id, "IN_PROGRESS", 0));
      var edits = executor.invokeAll(List.of(edit, edit));
      assertThat(List.of(edits.get(0).get(), edits.get(1).get()))
          .containsExactlyInAnyOrder(200, 409);
    }
  }

  private Map<String, Object> projectInput(String key) {
    return Map.of(
        "name",
        "Application",
        "projectKey",
        key,
        "description",
        "Integration project",
        "repositoryUrl",
        "",
        "defaultBranch",
        "main");
  }

  @Test
  void projectMembershipDoesNotGrantTaskAccessOrLeakCounts() throws Exception {
    Client admin = registered("Task Admin");
    Client member = registered("Project Member");
    String space = id(admin.call("POST", "/workspaces", Map.of("name", "Private Tasks"), 200));
    String project =
        id(admin.call("POST", "/workspaces/" + space + "/projects", projectInput("PRIVATE"), 200));
    joinProject(admin, member, space, project);
    String task =
        id(
            admin.call(
                "POST",
                "/projects/" + project + "/issues",
                issueInput("Private design", null, admin.id, "READY", 0),
                200));
    String child =
        id(
            admin.call(
                "POST",
                "/projects/" + project + "/issues",
                issueInput("Private child", task, admin.id, "READY", 0),
                200));

    assertThat(member.call("GET", "/projects/" + project + "/issues", null, 200).size()).isZero();
    assertThat(member.call("GET", "/projects/" + project, null, 200).get("taskCount").asLong())
        .isZero();
    assertThat(
            member
                .call("GET", "/workspaces/" + space + "/projects", null, 200)
                .get(0)
                .get("taskCount")
                .asLong())
        .isZero();
    member.call("GET", "/projects/" + project + "/issues?scope=ALL", null, 403);
    for (String hidden : List.of(task, child)) {
      member.call("GET", "/issues/" + hidden, null, 403);
      member.call("GET", "/issues/" + hidden + "/messages?after=1", null, 403);
      member.call("GET", "/issues/" + hidden + "/members", null, 403);
      member.call(
          "PATCH", "/issues/" + hidden, issueInput("Stolen", null, member.id, "DONE", 0), 403);
      member.call("DELETE", "/issues/" + hidden + "?version=0", null, 403);
      member.call(
          "POST",
          "/issues/" + hidden + "/messages",
          Map.of("body", "Unauthorized", "clientMessageId", UUID.randomUUID().toString()),
          403);
      member.call("POST", "/issues/" + hidden + "/members", Map.of("userId", member.id), 403);
      member.call(
          "POST",
          "/issues/" + hidden + "/accept",
          Map.of("version", 0, "note", "Unauthorized"),
          403);
    }
    member.call(
        "POST",
        "/projects/" + project + "/issues",
        issueInput("Hidden child", task, member.id, "READY", 0),
        403);
    String own =
        id(
            member.call(
                "POST",
                "/projects/" + project + "/issues",
                issueInput("Own task", null, null, "READY", 0),
                200));
    assertThat(
            member
                .call("GET", "/issues/" + own + "/members", null, 200)
                .get("canManage")
                .asBoolean())
        .isTrue();
    assertThat(member.call("GET", "/projects/" + project + "/issues", null, 200).size())
        .isEqualTo(1);
    assertThat(admin.call("GET", "/projects/" + project + "/issues?scope=ALL", null, 200).size())
        .isEqualTo(3);
    assertThat(
            admin
                .call("GET", "/projects/" + project + "/issues?scope=PARTICIPATING", null, 200)
                .size())
        .isEqualTo(2);
  }

  @Test
  void taskMembershipSharesFamilyHistoryAndRevocationBlocksEveryEntry() throws Exception {
    Client admin = registered("Admin");
    Client owner = registered("Owner");
    Client participant = registered("Participant");
    Client outsider = registered("Outsider");
    String space = id(admin.call("POST", "/workspaces", Map.of("name", "Shared Context"), 200));
    String project =
        id(admin.call("POST", "/workspaces/" + space + "/projects", projectInput("CONTEXT"), 200));
    joinProject(admin, owner, space, project);
    joinProject(admin, participant, space, project);
    String root =
        id(
            admin.call(
                "POST",
                "/projects/" + project + "/issues",
                issueInput("Root", null, owner.id, "READY", 0),
                200));
    String child =
        id(
            owner.call(
                "POST",
                "/projects/" + project + "/issues",
                issueInput("Child", root, owner.id, "READY", 0),
                200));
    owner.call(
        "POST",
        "/issues/" + child + "/messages",
        Map.of("body", "Earlier decision", "clientMessageId", UUID.randomUUID().toString()),
        200);
    owner.call("POST", "/issues/" + root + "/members", Map.of("userId", outsider.id), 400);
    owner.call("POST", "/issues/" + child + "/members", Map.of("userId", participant.id), 200);
    owner.call("POST", "/issues/" + root + "/members", Map.of("userId", participant.id), 200);
    assertThat(
            participant
                .call("GET", "/issues/" + child + "/members", null, 200)
                .get("rootIssueId")
                .asText())
        .isEqualTo(root);
    assertThat(
            participant
                .call("GET", "/issues/" + root + "/members", null, 200)
                .get("members")
                .size())
        .isEqualTo(3);
    assertThat(
            participant
                .call("GET", "/issues/" + child + "/messages", null, 200)
                .get(0)
                .get("body")
                .asText())
        .isEqualTo("Earlier decision");
    assertThat(participant.call("GET", "/projects/" + project + "/issues", null, 200).size())
        .isEqualTo(2);
    participant.call("POST", "/issues/" + root + "/members", Map.of("userId", admin.id), 403);
    participant.call("DELETE", "/issues/" + root + "/members/" + owner.id, null, 403);
    participant.call(
        "PATCH",
        "/issues/" + root,
        issueInput("Reassigned", null, participant.id, "READY", 0),
        403);
    participant.call(
        "PATCH", "/issues/" + child, issueInput("Progress", root, owner.id, "IN_PROGRESS", 0), 200);
    owner.call("DELETE", "/issues/" + root + "/members/" + owner.id, null, 409);
    owner.call("DELETE", "/issues/" + child + "/members/" + participant.id, null, 200);
    participant.call("GET", "/issues/" + root, null, 403);
    participant.call("GET", "/issues/" + child + "/messages", null, 403);
    participant.call(
        "POST",
        "/issues/" + child + "/messages",
        Map.of("body", "After removal", "clientMessageId", UUID.randomUUID().toString()),
        403);
    assertThat(participant.call("GET", "/projects/" + project + "/issues", null, 200).size())
        .isZero();
    assertThat(participant.call("GET", "/projects/" + project, null, 200).get("taskCount").asLong())
        .isZero();
  }

  @Test
  void assignmentTransferAddsMembersButChildOwnerCannotBroadenFamilyAccess() throws Exception {
    Client admin = registered("Admin");
    Client owner = registered("Root Owner");
    Client childOwner = registered("Child Owner");
    Client nextOwner = registered("Next Owner");
    String space = id(admin.call("POST", "/workspaces", Map.of("name", "Assignment"), 200));
    String project =
        id(admin.call("POST", "/workspaces/" + space + "/projects", projectInput("OWNER"), 200));
    joinProject(admin, owner, space, project);
    joinProject(admin, childOwner, space, project);
    joinProject(admin, nextOwner, space, project);
    String root =
        id(
            owner.call(
                "POST",
                "/projects/" + project + "/issues",
                issueInput("Root", null, owner.id, "READY", 0),
                200));
    String child =
        id(
            owner.call(
                "POST",
                "/projects/" + project + "/issues",
                issueInput("Child", root, childOwner.id, "READY", 0),
                200));
    assertThat(
            childOwner
                .call("GET", "/issues/" + child + "/members", null, 200)
                .get("canManage")
                .asBoolean())
        .isFalse();
    childOwner.call(
        "PATCH", "/issues/" + child, issueInput("Child", root, nextOwner.id, "READY", 0), 403);
    childOwner.call(
        "POST",
        "/projects/" + project + "/issues",
        issueInput("Sibling", root, nextOwner.id, "READY", 0),
        403);
    owner.call(
        "PATCH", "/issues/" + root, issueInput("Transferred", null, nextOwner.id, "READY", 0), 200);
    assertThat(
            nextOwner
                .call("GET", "/issues/" + root + "/members", null, 200)
                .get("canManage")
                .asBoolean())
        .isTrue();
    owner.call("POST", "/issues/" + root + "/members", Map.of("userId", admin.id), 403);
    JsonNode assigned =
        childOwner.call("GET", "/projects/" + project + "/issues?scope=ASSIGNED", null, 200);
    assertThat(assigned.size()).isEqualTo(2);
    assertThat(assigned.get(0).get("id").asText()).isEqualTo(root);
    childOwner.call(
        "PATCH",
        "/issues/" + child,
        issueInput("Child transferred", root, nextOwner.id, "READY", 0),
        200);
    nextOwner.call("DELETE", "/issues/" + root + "/members/" + childOwner.id, null, 200);
    childOwner.call("GET", "/issues/" + child, null, 403);
    nextOwner.call("DELETE", "/issues/" + root + "/members/" + owner.id, null, 200);
    owner.call("GET", "/issues/" + root, null, 403);
  }

  @Test
  void projectRemovalCascadesTaskMembershipAndAdminDemotionDoesNotKeepAccess() throws Exception {
    Client admin = registered("Admin");
    Client member = registered("Member");
    String space = id(admin.call("POST", "/workspaces", Map.of("name", "Removal"), 200));
    String project =
        id(admin.call("POST", "/workspaces/" + space + "/projects", projectInput("REMOVE"), 200));
    joinProject(admin, member, space, project);
    String root =
        id(
            admin.call(
                "POST",
                "/projects/" + project + "/issues",
                issueInput("Root", null, admin.id, "READY", 0),
                200));
    admin.call("POST", "/issues/" + root + "/members", Map.of("userId", member.id), 200);
    admin.call("DELETE", "/projects/" + project + "/members/" + member.id, null, 200);
    admin.call(
        "POST",
        "/projects/" + project + "/members",
        Map.of("userId", member.id, "role", "ADMIN"),
        200);
    member.call("GET", "/issues/" + root, null, 200);
    admin.call(
        "PATCH", "/projects/" + project + "/members/" + member.id, Map.of("role", "MEMBER"), 200);
    member.call("GET", "/issues/" + root, null, 403);
    assertThat(
            jdbc.queryForObject(
                "select count(*) from issue_members where root_issue_id=? and user_id=?",
                Long.class,
                root,
                member.id))
        .isZero();
    admin.call("POST", "/issues/" + root + "/members", Map.of("userId", member.id), 200);
    admin.call("DELETE", "/workspaces/" + space + "/members/" + member.id, null, 200);
    member.call("GET", "/issues/" + root, null, 403);
    assertThat(
            jdbc.queryForObject(
                "select count(*) from issue_members where root_issue_id=? and user_id=?",
                Long.class,
                root,
                member.id))
        .isZero();
  }

  @Test
  void concurrentMemberAddsAndAssignmentRemovalKeepMembershipConsistent() throws Exception {
    Client admin = registered("Admin");
    Client member = registered("Member");
    String space = id(admin.call("POST", "/workspaces", Map.of("name", "Membership race"), 200));
    String project =
        id(admin.call("POST", "/workspaces/" + space + "/projects", projectInput("RACE"), 200));
    joinProject(admin, member, space, project);
    String root =
        id(
            admin.call(
                "POST",
                "/projects/" + project + "/issues",
                issueInput("Root", null, admin.id, "READY", 0),
                200));
    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
      Callable<Integer> add =
          () -> admin.status("POST", "/issues/" + root + "/members", Map.of("userId", member.id));
      var added = executor.invokeAll(List.of(add, add));
      assertThat(List.of(added.get(0).get(), added.get(1).get())).containsOnly(200);
      var transfer =
          executor.submit(
              () ->
                  admin.status(
                      "PATCH",
                      "/issues/" + root,
                      issueInput("Transferred", null, member.id, "READY", 0)));
      var removal =
          executor.submit(
              () -> admin.status("DELETE", "/issues/" + root + "/members/" + member.id, null));
      assertThat(transfer.get()).isEqualTo(200);
      assertThat(removal.get()).isIn(200, 409);
      member.call("GET", "/issues/" + root, null, 200);
      assertThat(
              jdbc.queryForObject(
                  "select count(*) from issue_members where root_issue_id=? and user_id=?",
                  Long.class,
                  root,
                  member.id))
          .isEqualTo(1);
      admin.call("DELETE", "/issues/" + root + "/members/" + member.id, null, 409);
    }
  }

  @Test
  void personalViewsAggregateOnlyActualAssignmentsAndParticipationAcrossProjects()
      throws Exception {
    Client admin = registered("Personal admin");
    Client member = registered("Personal member");
    Client outsider = registered("Personal outsider");
    String space = id(admin.call("POST", "/workspaces", Map.of("name", "Personal views"), 200));
    String first =
        id(admin.call("POST", "/workspaces/" + space + "/projects", projectInput("ONE"), 200));
    String second =
        id(admin.call("POST", "/workspaces/" + space + "/projects", projectInput("TWO"), 200));
    joinProject(admin, member, space, first);
    admin.call(
        "POST",
        "/projects/" + second + "/members",
        Map.of("userId", member.id, "role", "MEMBER"),
        200);
    JsonNode parent =
        admin.call(
            "POST",
            "/projects/" + first + "/issues",
            issueInput("Parent owned by admin", null, admin.id, "READY", 0),
            200);
    JsonNode child =
        admin.call(
            "POST",
            "/projects/" + first + "/issues",
            issueInput("Child owned by member", id(parent), member.id, "READY", 0),
            200);
    JsonNode assigned =
        admin.call(
            "POST",
            "/projects/" + second + "/issues",
            issueInput("Search 100% literal", null, member.id, "IN_PROGRESS", 0),
            200);
    JsonNode completed =
        admin.call(
            "POST",
            "/projects/" + second + "/issues",
            issueInput("Completed task", null, member.id, "DONE", 0),
            200);
    JsonNode archived =
        admin.call(
            "POST",
            "/projects/" + second + "/issues",
            issueInput("Archived task", null, member.id, "READY", 0),
            200);
    admin.call("DELETE", "/issues/" + id(archived) + "?version=0", null, 200);
    JsonNode unrelated =
        admin.call(
            "POST",
            "/projects/" + second + "/issues",
            issueInput("Private admin task", null, admin.id, "READY", 0),
            200);
    String endpoint = "/workspaces/" + space + "/my-tasks";
    JsonNode mine = member.call("GET", endpoint, null, 200);
    assertThat(taskIds(mine)).containsExactlyInAnyOrder(id(child), id(assigned), id(completed));
    assertThat(mine.get("hasMore").asBoolean()).isFalse();
    JsonNode childRow =
        mine.get("items")
            .valueStream()
            .filter(row -> id(row).equals(id(child)))
            .findFirst()
            .orElseThrow();
    assertThat(childRow.get("parentId").asText()).isEqualTo(id(parent));
    assertThat(childRow.get("parentTitle").asText()).isEqualTo("Parent owned by admin");
    assertThat(childRow.get("projectKey").asText()).isEqualTo("ONE");
    assertThat(childRow.get("assigneeName").asText()).isEqualTo("Personal member");
    assertThat(taskIds(member.call("GET", endpoint + "?view=PARTICIPATING", null, 200)))
        .containsExactlyInAnyOrder(id(parent), id(child), id(assigned), id(completed));
    assertThat(taskIds(member.call("GET", endpoint + "?status=ACTIVE", null, 200)))
        .containsExactlyInAnyOrder(id(child), id(assigned));
    assertThat(taskIds(member.call("GET", endpoint + "?view=PARTICIPATING&status=ACTIVE", null, 200)))
        .containsExactlyInAnyOrder(id(parent), id(child), id(assigned));
    assertThat(taskIds(member.call("GET", endpoint + "?status=ALL", null, 200)))
        .containsExactlyInAnyOrder(id(child), id(assigned), id(completed));
    assertThat(taskIds(member.call("GET", endpoint + "?status=DONE", null, 200)))
        .containsExactly(id(completed));
    assertThat(taskIds(member.call("GET", endpoint + "?view=PARTICIPATING&status=DONE", null, 200)))
        .containsExactly(id(completed));
    assertThat(taskIds(member.call("GET", endpoint + "?projectId=" + first, null, 200)))
        .containsExactly(id(child));
    assertThat(taskIds(member.call("GET", endpoint + "?search=100%25", null, 200)))
        .containsExactly(id(assigned));
    assertThat(taskIds(member.call("GET", endpoint + "?search=one-2", null, 200)))
        .containsExactly(id(child));
    assertThat(taskIds(admin.call("GET", endpoint, null, 200)))
        .containsExactlyInAnyOrder(id(parent), id(unrelated));
    outsider.call("GET", endpoint, null, 403);
    member.call("GET", endpoint + "?view=ALL", null, 400);
    member.call("GET", endpoint + "?status=UNKNOWN", null, 400);
    member.call("GET", endpoint + "?offset=-1", null, 400);
    member.call("GET", endpoint + "?search=" + "x".repeat(201), null, 400);
  }

  @Test
  void personalViewsEnforceWorkspaceProjectAndLiveMembershipBoundaries() throws Exception {
    Client admin = registered("Views owner");
    Client member = registered("Views participant");
    String space = id(admin.call("POST", "/workspaces", Map.of("name", "First workspace"), 200));
    String project =
        id(admin.call("POST", "/workspaces/" + space + "/projects", projectInput("FIRST"), 200));
    joinProject(admin, member, space, project);
    JsonNode issue =
        admin.call(
            "POST",
            "/projects/" + project + "/issues",
            issueInput("Shared discussion", null, admin.id, "READY", 0),
            200);
    admin.call("POST", "/issues/" + id(issue) + "/members", Map.of("userId", member.id), 200);
    String endpoint = "/workspaces/" + space + "/my-tasks?view=PARTICIPATING";
    assertThat(taskIds(member.call("GET", endpoint, null, 200))).containsExactly(id(issue));
    String otherSpace =
        id(admin.call("POST", "/workspaces", Map.of("name", "Other workspace"), 200));
    String otherProject =
        id(
            admin.call(
                "POST", "/workspaces/" + otherSpace + "/projects", projectInput("OTHER"), 200));
    joinProject(admin, member, otherSpace, otherProject);
    JsonNode otherIssue =
        admin.call(
            "POST",
            "/projects/" + otherProject + "/issues",
            issueInput("Other workspace task", null, member.id, "READY", 0),
            200);
    assertThat(taskIds(member.call("GET", endpoint, null, 200))).doesNotContain(id(otherIssue));
    member.call("GET", endpoint + "&projectId=" + otherProject, null, 403);
    admin.call("DELETE", "/issues/" + id(issue) + "/members/" + member.id, null, 200);
    assertThat(taskIds(member.call("GET", endpoint, null, 200))).isEmpty();
    admin.call("POST", "/issues/" + id(issue) + "/members", Map.of("userId", member.id), 200);
    admin.call("DELETE", "/projects/" + project + "/members/" + member.id, null, 200);
    assertThat(taskIds(member.call("GET", endpoint, null, 200))).isEmpty();
    member.call("GET", endpoint + "&projectId=" + project, null, 403);
    admin.call(
        "POST",
        "/projects/" + project + "/members",
        Map.of("userId", member.id, "role", "ADMIN"),
        200);
    assertThat(taskIds(member.call("GET", endpoint, null, 200))).isEmpty();
    admin.call("POST", "/issues/" + id(issue) + "/members", Map.of("userId", member.id), 200);
    admin.call(
        "PATCH",
        "/issues/" + id(issue),
        issueInput("Shared discussion", null, admin.id, "DONE", 0),
        200);
    admin.call("DELETE", "/projects/" + project, null, 200);
    assertThat(taskIds(member.call("GET", endpoint + "&status=ALL", null, 200))).isEmpty();
    admin.call("DELETE", "/workspaces/" + space + "/members/" + member.id, null, 200);
    member.call("GET", endpoint, null, 403);
  }

  @Test
  void personalViewsPaginateInStableOrderWithoutIncludingAnUnassignedParent() throws Exception {
    Client user = registered("Paged task owner");
    String space = id(user.call("POST", "/workspaces", Map.of("name", "Paged views"), 200));
    String project =
        id(user.call("POST", "/workspaces/" + space + "/projects", projectInput("PAGE"), 200));
    JsonNode root =
        user.call(
            "POST",
            "/projects/" + project + "/issues",
            issueInput("Unassigned root", null, null, "BACKLOG", 0),
            200);
    Set<String> expected = new HashSet<>();
    for (int index = 0; index < 51; index++) {
      JsonNode child =
          user.call(
              "POST",
              "/projects/" + project + "/issues",
              issueInput("Child " + index, id(root), user.id, "READY", 0),
              200);
      expected.add(id(child));
    }
    String endpoint = "/workspaces/" + space + "/my-tasks";
    JsonNode first = user.call("GET", endpoint, null, 200);
    JsonNode second = user.call("GET", endpoint + "?offset=50", null, 200);
    assertThat(first.get("items").size()).isEqualTo(50);
    assertThat(first.get("hasMore").asBoolean()).isTrue();
    assertThat(second.get("items").size()).isEqualTo(1);
    assertThat(second.get("hasMore").asBoolean()).isFalse();
    Set<String> received = new HashSet<>(taskIds(first));
    received.addAll(taskIds(second));
    assertThat(received).isEqualTo(expected);
    assertThat(taskIds(first)).isEqualTo(taskIds(user.call("GET", endpoint, null, 200)));
  }

  private List<String> taskIds(JsonNode page) {
    return page.get("items").valueStream().map(this::id).toList();
  }

  private void joinProject(Client admin, Client member, String space, String project)
      throws Exception {
    String invitation =
        id(
            admin.call(
                "POST",
                "/workspaces/" + space + "/invitations",
                Map.of("email", member.email),
                200));
    member.call("POST", "/invitations/" + invitation + "/accept", null, 200);
    admin.call(
        "POST",
        "/projects/" + project + "/members",
        Map.of("userId", member.id, "role", "MEMBER"),
        200);
  }

  private Map<String, Object> issueInput(
      String title, String parent, String assignee, String status, long version) {
    Map<String, Object> input = new HashMap<>();
    input.put("title", title);
    input.put("description", "Goal");
    input.put("acceptance", "Verified");
    input.put("branch", "feature/task");
    input.put("parentId", parent);
    input.put("assigneeId", assignee);
    input.put("status", status);
    input.put("version", version);
    return input;
  }

  private String id(JsonNode node) {
    return node.get("id").asText();
  }

  private Client registered(String name) throws Exception {
    Client client = new Client();
    client.email = UUID.randomUUID() + "@example.com";
    client.id =
        id(
            client.call(
                "POST",
                "/auth/register",
                Map.of("email", client.email, "password", "SecurePass123!", "displayName", name),
                201));
    return client;
  }

  private class Client {
    final HttpClient http =
        HttpClient.newBuilder()
            .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
            .build();
    String email;
    String id;

    int status(String method, String path, Object body) throws Exception {
      var tokenRequest =
          HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/auth/csrf"))
              .GET()
              .build();
      var tokenResponse = http.send(tokenRequest, HttpResponse.BodyHandlers.ofString());
      var request =
          HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api" + path))
              .header("Content-Type", "application/json")
              .header("X-XSRF-TOKEN", json.readTree(tokenResponse.body()).get("token").asText())
              .method(method, HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
              .build();
      return http.send(request, HttpResponse.BodyHandlers.ofString()).statusCode();
    }

    JsonNode call(String method, String path, Object body, int expected) throws Exception {
      return raw(method, path, body, true, expected);
    }

    JsonNode raw(String method, String path, Object body, boolean csrf, int expected)
        throws Exception {
      var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api" + path));
      if (!method.equals("GET") && csrf) {
        var tokenRequest =
            HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/auth/csrf"))
                .GET()
                .build();
        var tokenResponse = http.send(tokenRequest, HttpResponse.BodyHandlers.ofString());
        request.header("X-XSRF-TOKEN", json.readTree(tokenResponse.body()).get("token").asText());
      }
      request.header("Content-Type", "application/json");
      request.method(
          method,
          body == null
              ? HttpRequest.BodyPublishers.noBody()
              : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
      var response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
      assertThat(response.statusCode())
          .as(method + " " + path + " " + response.body())
          .isEqualTo(expected);
      return response.body().isBlank() ? json.nullNode() : json.readTree(response.body());
    }
  }
}
