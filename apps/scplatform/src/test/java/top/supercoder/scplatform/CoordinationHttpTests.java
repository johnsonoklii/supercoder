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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.*;
import top.supercoder.scplatform.coordination.application.CoordinationService;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "spring.datasource.url=${TEST_DATABASE_URL:jdbc:h2:mem:coordination;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1}",
      "spring.datasource.username=${TEST_DATABASE_USERNAME:sa}",
      "spring.datasource.password=${TEST_DATABASE_PASSWORD:}",
      "supercoder.git.worker-enabled=false"
    })
class CoordinationHttpTests {
  @Value("${local.server.port}")
  int port;

  @Autowired ObjectMapper json;
  @Autowired JdbcTemplate jdbc;
  @Autowired CoordinationService coordination;
  @Autowired PlatformTransactionManager transactions;

  record Team(
      Client source,
      Client target,
      Client observer,
      String workspace,
      String sourceProject,
      String targetProject,
      String root) {}

  @Test
  void coordinationTasksDoNotCreateBranchesOrChangeKindsAndLegacyTasksKeepTheirRules()
      throws Exception {
    Team team = team();
    var root = team.source.call("GET", "/issues/" + team.root, null, 200);
    assertThat(root.path("kind").asString()).isEqualTo("COORDINATION");
    assertThat(root.path("branch").asString()).isEmpty();
    assertThat(
            jdbc.queryForObject(
                "select count(*) from issue_git_branches where issue_id=?", Long.class, team.root))
        .isZero();
    var edit = taskInput("Changed", team.source.id, "DEVELOPMENT");
    edit.put("version", 0);
    team.source.call("PATCH", "/issues/" + team.root, edit, 409);
    edit.put("kind", "COORDINATION");
    edit.put("status", "DONE");
    team.source.call("PATCH", "/issues/" + team.root, edit, 409);
    var child = taskInput("Legacy child", team.source.id, "DEVELOPMENT");
    child.put("parentId", team.root);
    team.source.call("POST", "/projects/" + team.sourceProject + "/issues", child, 400);
  }

  @Test
  void coordinationMembersCanDiscussButOnlyManagersCanEditTheMainTask() throws Exception {
    Team team = team();
    team.source.call(
        "POST",
        "/projects/" + team.sourceProject + "/members",
        Map.of("userId", team.observer.id, "role", "MEMBER"),
        200);
    team.source.call(
        "POST", "/issues/" + team.root + "/members", Map.of("userId", team.observer.id), 200);
    var edit = taskInput("Updated main task", team.source.id, "COORDINATION");
    edit.put("version", 0);
    team.observer.call("PATCH", "/issues/" + team.root, edit, 403);
    team.observer.call(
        "POST",
        room(team) + "/messages",
        Map.of("clientMessageId", UUID.randomUUID().toString(), "body", "补充共同协议"),
        200);
    team.source.call("PATCH", "/issues/" + team.root, edit, 200);
  }

  @Test
  void invitationRetriesCannotChangeTheTargetProjectOrOwner() throws Exception {
    Team team = team();
    team.target.call(
        "POST",
        "/projects/" + team.targetProject + "/members",
        Map.of("userId", team.observer.id, "role", "MEMBER"),
        200);
    project(team.target, team.workspace, "SECOND");
    var input = new HashMap<>(requestInput(team, "Marketing API"));
    team.source.call("POST", room(team) + "/requests", input, 200);
    input.put("ownerEmail", team.observer.email);
    team.source.call("POST", room(team) + "/requests", input, 409);
    input.put("ownerEmail", team.target.email);
    input.put("projectKey", "SECOND");
    team.source.call("POST", room(team) + "/requests", input, 409);
    assertThat(team.source.call("GET", room(team), null, 200).path("links").size()).isEqualTo(1);
  }

  @Test
  void statusChangesRequireTheOwnerOrProjectAdminAndPreserveTaskFields() throws Exception {
    Team team = team();
    team.source.call(
        "POST",
        "/projects/" + team.sourceProject + "/members",
        Map.of("userId", team.observer.id, "role", "MEMBER"),
        200);
    team.source.call(
        "POST", "/issues/" + team.root + "/members", Map.of("userId", team.observer.id), 200);
    team.observer.call(
        "POST", room(team) + "/status", Map.of("taskVersion", 0, "status", "READY"), 403);
    var edit = taskInput("订单优惠协调", team.observer.id, "COORDINATION");
    edit.put("description", "保留共同目标");
    edit.put("version", 0);
    team.source.call("PATCH", "/issues/" + team.root, edit, 200);
    team.source.call(
        "POST", room(team) + "/status", Map.of("taskVersion", 1, "status", "READY"), 200);
    team.observer.call(
        "POST", room(team) + "/status", Map.of("taskVersion", 2, "status", "IN_PROGRESS"), 200);
    var updated = team.source.call("GET", "/issues/" + team.root, null, 200);
    assertThat(updated.path("version").asLong()).isEqualTo(3);
    assertThat(updated.path("assigneeId").asString()).isEqualTo(team.observer.id);
    assertThat(updated.path("description").asString()).isEqualTo("保留共同目标");
    assertThat(updated.path("title").asString()).isEqualTo("订单优惠协调");
    team.source.call(
        "POST", room(team) + "/status", Map.of("taskVersion", 2, "status", "IN_REVIEW"), 409);
    team.source.call(
        "POST", room(team) + "/status", Map.of("taskVersion", 3, "status", "DONE"), 409);
    team.source.call("POST", room(team) + "/status", Map.of("status", "READY"), 400);
    team.source.call(
        "POST", room(team) + "/status", Map.of("taskVersion", -1, "status", "READY"), 400);
    team.source.call(
        "POST", room(team) + "/status", Map.of("taskVersion", 3, "status", "UNKNOWN"), 400);
    accept(team, request(team, "Marketing API"));
    team.target.call(
        "POST", room(team) + "/status", Map.of("taskVersion", 3, "status", "READY"), 403);
    assertThat(team.source.call("GET", room(team), null, 200).path("status").asString())
        .isEqualTo("IN_PROGRESS");
  }

  @Test
  void noticesUseTypedDestinationsAndNeverGrantAccessThroughLinks() throws Exception {
    Team team = team();
    String invitation = request(team, "Marketing API");
    var pending = team.target.call("GET", "/coordination-notices", null, 200).get(0);
    assertThat(pending.path("destination").asString()).isEqualTo("INVITATION");
    assertThat(pending.path("projectId").isNull()).isTrue();
    assertThat(pending.path("issueId").isNull()).isTrue();
    String child = accept(team, invitation);
    align(team, 1);
    var notices = team.target.call("GET", "/coordination-notices", null, 200);
    boolean hasBaseline = false;
    for (var notice : notices) {
      hasBaseline |= notice.path("destination").asString().equals("BASELINE");
    }
    assertThat(hasBaseline).isTrue();
    team.target.call(
        "POST", "/issues/" + child + "/coordination/adopt", Map.of("revision", 1), 200);
    String delivery =
        team.target
            .call("POST", "/issues/" + child + "/coordination/deliveries", deliveryInput(1), 200)
            .path("id")
            .asString();
    var submitted = team.source.call("GET", "/coordination-notices", null, 200).get(0);
    assertThat(submitted.path("destination").asString()).isEqualTo("DELIVERIES");
    assertThat(submitted.path("issueId").isNull()).isTrue();
    team.source.call(
        "POST",
        room(team) + "/deliveries/" + delivery + "/review",
        Map.of("revision", 1, "accepted", false, "note", "补充幂等说明"),
        200);
    var returned = team.target.call("GET", "/coordination-notices", null, 200).get(0);
    assertThat(returned.path("destination").asString()).isEqualTo("TASK");
    assertThat(returned.path("projectId").asString()).isEqualTo(team.targetProject);
    assertThat(returned.path("issueId").asString()).isEqualTo(child);
    team.source.call(
        "POST", room(team) + "/links/" + invitation + "/cancel", Map.of("reason", "取消本轮"), 200);
    assertThat(team.target.call("GET", "/coordination-notices", null, 200).size()).isZero();
  }

  @Test
  void invitationRequiresRecipientConsentAndDoesNotGrantProjectOrSiblingAccess() throws Exception {
    Team team = team();
    String invitation = request(team, "Marketing API");
    team.target.call("GET", room(team), null, 403);
    team.target.call("GET", "/issues/" + team.root, null, 403);
    assertThat(team.target.call("GET", index(team), null, 200).path("invitations").size())
        .isEqualTo(1);
    team.observer.call("POST", "/coordination-requests/" + invitation + "/accept", Map.of(), 403);
    String child = accept(team, invitation);
    var membership = team.target.call("GET", "/issues/" + child + "/members", null, 200);
    assertThat(membership.path("coordinationLocked").asBoolean()).isTrue();
    assertThat(membership.path("canAssign").asBoolean()).isFalse();
    var view = team.target.call("GET", room(team), null, 200);
    assertThat(view.path("manager").asBoolean()).isFalse();
    team.target.call("GET", "/projects/" + team.sourceProject, null, 403);
    team.target.call("GET", "/projects/" + team.sourceProject + "/issues", null, 403);
    team.source.call("GET", "/issues/" + child, null, 403);
    team.source.call("GET", "/issues/" + child + "/messages", null, 403);
    assertThat(
            jdbc.queryForObject(
                "select count(*) from issue_members where root_issue_id=? and user_id=?",
                Long.class,
                child,
                team.source.id))
        .isZero();
    var message = Map.of("clientMessageId", UUID.randomUUID().toString(), "body", "共同对齐接口约定");
    JsonNode first = team.target.call("POST", room(team) + "/messages", message, 200);
    JsonNode retry = team.target.call("POST", room(team) + "/messages", message, 200);
    assertThat(first.path("id").asLong()).isEqualTo(retry.path("id").asLong());
    assertThat(team.source.call("GET", room(team) + "/messages", null, 200).size()).isEqualTo(1);
    team.observer.call("GET", room(team) + "/messages", null, 403);
    team.target.call("POST", room(team) + "/requests", requestInput(team, "forbidden"), 403);
  }

  @Test
  void fullHumanWorkflowRequiresJointConfirmationAdoptionAndExplicitAcceptance() throws Exception {
    Team team = team();
    String invitation = request(team, "Marketing API");
    String child = accept(team, invitation);
    team.source.call(
        "POST",
        room(team) + "/finish",
        Map.of("taskVersion", 0, "revision", 1, "note", "premature"),
        409);
    var edit = taskInput("Marketing API", team.target.id, "DEVELOPMENT");
    edit.put("version", 0);
    edit.put("status", "IN_PROGRESS");
    team.target.call("PATCH", "/issues/" + child, edit, 409);
    draft(team, 0);
    team.source.call("POST", room(team) + "/confirm", Map.of("revision", 1), 200);
    team.source.call("POST", room(team) + "/publish", Map.of("revision", 1), 409);
    team.target.call("POST", room(team) + "/confirm", Map.of("revision", 1), 200);
    team.target.call("POST", room(team) + "/publish", Map.of("revision", 1), 403);
    team.source.call("POST", room(team) + "/publish", Map.of("revision", 1), 200);
    var context = team.target.call("GET", "/issues/" + child + "/coordination", null, 200);
    assertThat(context.path("publishedRevision").asLong()).isEqualTo(1);
    assertThat(context.path("adoptedRevision").asLong()).isZero();
    team.target.call(
        "POST", "/issues/" + child + "/coordination/deliveries", deliveryInput(1), 409);
    team.target.call(
        "POST", "/issues/" + child + "/coordination/adopt", Map.of("revision", 1), 200);
    team.target.call("PATCH", "/issues/" + child, edit, 200);
    String delivery =
        team.target
            .call("POST", "/issues/" + child + "/coordination/deliveries", deliveryInput(1), 200)
            .path("id")
            .asString();
    team.source.call(
        "POST",
        room(team) + "/deliveries/" + delivery + "/review",
        Map.of("revision", 1, "accepted", false, "note", "请修复取消释放场景"),
        200);
    assertThat(
            team.target
                .call("GET", "/issues/" + child + "/coordination", null, 200)
                .path("deliveries")
                .get(0)
                .path("state")
                .asString())
        .isEqualTo("CHANGES_REQUESTED");
    String repaired =
        team.target
            .call("POST", "/issues/" + child + "/coordination/deliveries", deliveryInput(1), 200)
            .path("id")
            .asString();
    team.source.call(
        "POST",
        room(team) + "/deliveries/" + repaired + "/review",
        Map.of("revision", 1, "accepted", true, "note", "已完成联调复测"),
        200);
    assertThat(team.source.call("GET", room(team), null, 200).path("status").asString())
        .isEqualTo("BACKLOG");
    team.source.call(
        "POST",
        room(team) + "/finish",
        Map.of("taskVersion", 0, "revision", 1, "note", "人工整体验收通过"),
        200);
    assertThat(team.source.call("GET", room(team), null, 200).path("status").asString())
        .isEqualTo("DONE");
    team.target.call(
        "POST",
        room(team) + "/messages",
        Map.of("clientMessageId", UUID.randomUUID().toString(), "body", "closed"),
        409);
    assertThat(
            team.target
                .call("GET", "/issues/" + child + "/members", null, 200)
                .path("coordinationLocked")
                .asBoolean())
        .isFalse();
    team.source.call(
        "POST", room(team) + "/status", Map.of("taskVersion", 1, "status", "IN_PROGRESS"), 200);
    var reopened = team.source.call("GET", "/issues/" + team.root, null, 200);
    assertThat(reopened.path("status").asString()).isEqualTo("IN_PROGRESS");
    assertThat(reopened.path("acceptedBy").isNull()).isTrue();
    assertThat(reopened.path("acceptanceNote").isNull()).isTrue();
    assertThat(reopened.path("acceptedAt").isNull()).isTrue();
    team.target.call(
        "POST",
        room(team) + "/messages",
        Map.of("clientMessageId", UUID.randomUUID().toString(), "body", "重新讨论"),
        200);
    team.source.call(
        "POST", room(team) + "/status", Map.of("taskVersion", 2, "status", "DONE"), 409);
    team.source.call(
        "POST",
        room(team) + "/finish",
        Map.of("taskVersion", 2, "revision", 1, "note", "重新验收"),
        200);
  }

  @Test
  void aNewBaselineRequiresFreshConfirmationsAdoptionAndNewDeliveryEvidence() throws Exception {
    Team team = team();
    String child = accept(team, request(team, "Marketing API"));
    align(team, 1);
    team.target.call(
        "POST", "/issues/" + child + "/coordination/adopt", Map.of("revision", 1), 200);
    String oldDelivery =
        team.target
            .call("POST", "/issues/" + child + "/coordination/deliveries", deliveryInput(1), 200)
            .path("id")
            .asString();
    draft(team, 1);
    team.source.call("POST", room(team) + "/publish", Map.of("revision", 2), 409);
    assertThat(
            team.target
                .call("GET", "/issues/" + child + "/coordination", null, 200)
                .path("publishedRevision")
                .asLong())
        .isEqualTo(1);
    team.source.call("POST", room(team) + "/confirm", Map.of("revision", 1), 409);
    team.source.call("POST", room(team) + "/confirm", Map.of("revision", 2), 200);
    team.target.call("POST", room(team) + "/confirm", Map.of("revision", 2), 200);
    team.source.call("POST", room(team) + "/publish", Map.of("revision", 2), 200);
    team.target.call(
        "POST", "/issues/" + child + "/coordination/deliveries", deliveryInput(2), 409);
    team.source.call(
        "POST",
        room(team) + "/deliveries/" + oldDelivery + "/review",
        Map.of("revision", 2, "accepted", true, "note", "不能使用旧证据"),
        409);
    assertThat(team.source.call("GET", room(team), null, 200).path("baselines").size())
        .isEqualTo(2);
    team.source.call(
        "POST",
        room(team) + "/finish",
        Map.of("taskVersion", 0, "revision", 2, "note", "invalid"),
        409);
  }

  @Test
  void cancellationAndProjectRemovalRevokeCommonHistoryAndInvalidateThePlan() throws Exception {
    Team team = team();
    String link = request(team, "Marketing API");
    String child = accept(team, link);
    align(team, 1);
    team.source.call(
        "POST", room(team) + "/links/" + link + "/cancel", Map.of("reason", "调整协作范围"), 200);
    team.target.call("GET", room(team), null, 403);
    team.target.call("GET", room(team) + "/messages", null, 403);
    assertThat(team.target.call("GET", "/issues/" + child + "/coordination", null, 200).isNull())
        .isTrue();
    var view = team.source.call("GET", room(team), null, 200);
    assertThat(view.path("publishedRevision").asLong()).isZero();
    assertThat(view.path("revision").asLong()).isEqualTo(2);
    assertThat(team.target.call("GET", "/coordination-notices", null, 200).size()).isZero();

    Team second = team();
    String secondChild = accept(second, request(second, "Remove owner"));
    jdbc.update(
        "delete from project_members where project_id=? and user_id=?",
        second.targetProject,
        second.target.id);
    second.target.call("GET", room(second), null, 403);
    second.target.call("GET", "/issues/" + secondChild + "/coordination", null, 403);
    assertThat(second.target.call("GET", "/coordination-notices", null, 200).size()).isZero();
  }

  @Test
  void childMembersCanReadOnlyTheirPublishedBriefAndCannotConfirmForTheirOwner() throws Exception {
    Team team = team();
    String child = accept(team, request(team, "Marketing API"));
    align(team, 1);
    team.target.call(
        "POST",
        "/projects/" + team.targetProject + "/members",
        Map.of("userId", team.observer.id, "role", "MEMBER"),
        200);
    team.target.call(
        "POST", "/issues/" + child + "/members", Map.of("userId", team.observer.id), 200);
    var context = team.observer.call("GET", "/issues/" + child + "/coordination", null, 200);
    assertThat(context.path("baseline").path("protocol").asString()).isEqualTo("接口协议V1");
    assertThat(context.path("canOpenRoom").asBoolean()).isFalse();
    assertThat(context.path("canDeliver").asBoolean()).isFalse();
    team.observer.call("GET", room(team), null, 403);
    team.observer.call("POST", room(team) + "/confirm", Map.of("revision", 1), 403);
    team.observer.call(
        "POST", "/issues/" + child + "/coordination/adopt", Map.of("revision", 1), 403);
    team.observer.call(
        "POST", "/issues/" + child + "/coordination/deliveries", deliveryInput(1), 403);
  }

  @Test
  void concurrentAcceptsCreateOneChildAndRequestRetriesDoNotDuplicateNotifications()
      throws Exception {
    Team team = team();
    var input = requestInput(team, "Concurrent");
    String link =
        team.source.call("POST", room(team) + "/requests", input, 200).path("id").asString();
    team.source.call("POST", room(team) + "/requests", input, 200);
    assertThat(
            jdbc.queryForObject(
                "select count(*) from coordination_links where root_id=?", Long.class, team.root))
        .isEqualTo(1);
    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
      Callable<JsonNode> accept =
          () ->
              team.target.call("POST", "/coordination-requests/" + link + "/accept", Map.of(), 200);
      var results = executor.invokeAll(List.of(accept, accept));
      assertThat(results.get(0).get().path("childId").asString())
          .isEqualTo(results.get(1).get().path("childId").asString());
    }
    assertThat(
            jdbc.queryForObject(
                "select count(*) from issues where project_id=?", Long.class, team.targetProject))
        .isEqualTo(1);
    assertThat(team.target.call("GET", "/coordination-notices", null, 200).size()).isGreaterThan(0);
  }

  @Test
  void existingTasksMustBelongToTheTargetProjectOwnerAndHaveNoLegacyFamily() throws Exception {
    Team team = team();
    String existing =
        team.target
            .call(
                "POST",
                "/projects/" + team.targetProject + "/issues",
                taskInput("Existing", team.target.id, "DEVELOPMENT"),
                200)
            .path("id")
            .asString();
    String link = request(team, "Existing association");
    team.target.call(
        "POST",
        "/coordination-requests/" + link + "/accept",
        Map.of("existingIssueId", team.root),
        403);
    team.target.call(
        "POST",
        "/coordination-requests/" + link + "/accept",
        Map.of("existingIssueId", existing),
        200);
    var nested = taskInput("Nested", team.target.id, "DEVELOPMENT");
    nested.put("parentId", existing);
    team.target.call("POST", "/projects/" + team.targetProject + "/issues", nested, 409);
    team.target.call("DELETE", "/issues/" + existing + "?version=0", null, 409);
  }

  @Test
  void requestAndAcceptanceNotificationsAreTransactionalAndConflictsKeepTheDraft()
      throws Exception {
    Team team = team();
    assertThatThrownBy(
            () ->
                new TransactionTemplate(transactions)
                    .executeWithoutResult(
                        status -> {
                          coordination.request(
                              team.source.id,
                              team.root,
                              new CoordinationService.RequestInput(
                                  UUID.randomUUID().toString(),
                                  "MARKET",
                                  team.target.email,
                                  "Rollback",
                                  "brief",
                                  0));
                          throw new IllegalStateException("rollback");
                        }))
        .isInstanceOf(IllegalStateException.class);
    assertThat(
            jdbc.queryForObject(
                "select count(*) from coordination_links where root_id=?", Long.class, team.root))
        .isZero();
    assertThat(team.target.call("GET", "/coordination-notices", null, 200).size()).isZero();
    accept(team, request(team, "Task"));
    draft(team, 0);
    team.source.call(
        "POST",
        room(team) + "/baselines",
        Map.of(
            "requestId",
            UUID.randomUUID().toString(),
            "revision",
            0,
            "requirements",
            "stale",
            "protocol",
            "stale",
            "acceptance",
            "stale"),
        409);
    assertThat(team.source.call("GET", room(team), null, 200).path("baselines").size())
        .isEqualTo(1);
  }

  private void align(Team team, int revision) throws Exception {
    draft(team, revision - 1);
    team.source.call("POST", room(team) + "/confirm", Map.of("revision", revision), 200);
    team.target.call("POST", room(team) + "/confirm", Map.of("revision", revision), 200);
    team.source.call("POST", room(team) + "/publish", Map.of("revision", revision), 200);
  }

  private JsonNode draft(Team team, int previous) throws Exception {
    return team.source.call(
        "POST",
        room(team) + "/baselines",
        Map.of(
            "requestId",
            UUID.randomUUID().toString(),
            "revision",
            previous,
            "requirements",
            "共同需求",
            "protocol",
            "接口协议V" + (previous + 1),
            "acceptance",
            "完整链路通过"),
        200);
  }

  private Map<String, Object> deliveryInput(int revision) {
    return Map.of(
        "requestId",
        UUID.randomUUID().toString(),
        "revision",
        revision,
        "summary",
        "开发与接口交付",
        "commitSha",
        "a".repeat(40),
        "testReport",
        "接口、取消与幂等测试通过");
  }

  private String request(Team team, String title) throws Exception {
    return team.source
        .call("POST", room(team) + "/requests", requestInput(team, title), 200)
        .path("id")
        .asString();
  }

  private Map<String, Object> requestInput(Team team, String title) {
    return Map.of(
        "requestId",
        UUID.randomUUID().toString(),
        "projectKey",
        "MARKET",
        "ownerEmail",
        team.target.email,
        "title",
        title,
        "brief",
        "提供优惠计算与释放接口",
        "revision",
        0);
  }

  private String accept(Team team, String link) throws Exception {
    return team.target
        .call("POST", "/coordination-requests/" + link + "/accept", Map.of(), 200)
        .path("childId")
        .asString();
  }

  private String room(Team team) {
    return "/coordination/" + team.root;
  }

  private String index(Team team) {
    return "/workspaces/" + team.workspace + "/coordination";
  }

  private Map<String, Object> taskInput(String title, String owner, String kind) {
    var input = new HashMap<String, Object>();
    input.put("title", title);
    input.put("assigneeId", owner);
    input.put("kind", kind);
    input.put("status", "BACKLOG");
    input.put("description", "");
    input.put("acceptance", "");
    input.put("branch", "");
    return input;
  }

  private Team team() throws Exception {
    Client source = register("商家负责人"), target = register("营销负责人"), observer = register("普通成员");
    String workspace =
        source.call("POST", "/workspaces", Map.of("name", "跨团队协作"), 200).path("id").asString();
    for (Client client : List.of(target, observer)) {
      String invitation =
          source
              .call(
                  "POST",
                  "/workspaces/" + workspace + "/invitations",
                  Map.of("email", client.email),
                  200)
              .path("id")
              .asString();
      client.call("POST", "/invitations/" + invitation + "/accept", null, 200);
    }
    String sourceProject = project(source, workspace, "MERCHANT"),
        targetProject = project(target, workspace, "MARKET");
    String root =
        source
            .call(
                "POST",
                "/projects/" + sourceProject + "/issues",
                taskInput("订单优惠协调", source.id, "COORDINATION"),
                200)
            .path("id")
            .asString();
    return new Team(source, target, observer, workspace, sourceProject, targetProject, root);
  }

  private String project(Client user, String workspace, String key) throws Exception {
    return user.call(
            "POST",
            "/workspaces/" + workspace + "/projects",
            Map.of(
                "name",
                key,
                "projectKey",
                key,
                "description",
                "",
                "repositoryUrl",
                "",
                "defaultBranch",
                "main"),
            200)
        .path("id")
        .asString();
  }

  private Client register(String name) throws Exception {
    Client user = new Client();
    user.email = UUID.randomUUID() + "@example.com";
    user.id =
        user.call(
                "POST",
                "/auth/register",
                Map.of("email", user.email, "displayName", name, "password", "Coordination123!"),
                201)
            .path("id")
            .asString();
    return user;
  }

  private class Client {
    String id, email;
    final HttpClient http =
        HttpClient.newBuilder()
            .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
            .build();

    JsonNode call(String method, String path, Object body, int expected) throws Exception {
      var builder =
          HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api" + path))
              .header("Content-Type", "application/json");
      if (!method.equals("GET")) {
        var csrf =
            http.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/auth/csrf"))
                    .GET()
                    .build(),
                HttpResponse.BodyHandlers.ofString());
        builder.header("X-XSRF-TOKEN", json.readTree(csrf.body()).path("token").asString());
      }
      var response =
          http.send(
              builder
                  .method(
                      method,
                      body == null
                          ? HttpRequest.BodyPublishers.noBody()
                          : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
                  .build(),
              HttpResponse.BodyHandlers.ofString());
      assertThat(response.statusCode())
          .as(method + " " + path + ": " + response.body())
          .isEqualTo(expected);
      return response.body().isBlank() ? json.nullNode() : json.readTree(response.body());
    }
  }
}
