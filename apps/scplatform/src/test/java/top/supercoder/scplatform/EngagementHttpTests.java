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
import top.supercoder.scplatform.task.application.TaskService;
import top.supercoder.scplatform.task.domain.Issue.Status;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "spring.datasource.url=${TEST_DATABASE_URL:jdbc:h2:mem:engagement;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1}",
      "spring.datasource.username=${TEST_DATABASE_USERNAME:sa}",
      "spring.datasource.password=${TEST_DATABASE_PASSWORD:}"
    })
class EngagementHttpTests {
  @Value("${local.server.port}")
  int port;

  @Autowired ObjectMapper json;
  @Autowired JdbcTemplate jdbc;
  @Autowired PlatformTransactionManager transactions;
  @Autowired TaskService tasks;

  record Team(Client admin, Client member, Client outsider, String workspace, String project) {}

  @Test
  void mentionRetryIsIdempotentAndInvalidMentionsRollback() throws Exception {
    Team team = team();
    String issue =
        id(
            team.admin.call(
                "POST",
                "/projects/" + team.project + "/issues",
                input("Mention task", null, team.member.id, "READY", 0),
                200));
    String clientId = UUID.randomUUID().toString();
    var body =
        Map.of(
            "body",
            "@Member please check",
            "clientMessageId",
            clientId,
            "mentionedUserIds",
            List.of(team.member.id, team.member.id));
    JsonNode first = team.admin.call("POST", "/issues/" + issue + "/messages", body, 200);
    JsonNode retry = team.admin.call("POST", "/issues/" + issue + "/messages", body, 200);
    assertThat(first.get("id")).isEqualTo(retry.get("id"));
    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
      Callable<JsonNode> resend =
          () -> team.admin.call("POST", "/issues/" + issue + "/messages", body, 200);
      var responses = executor.invokeAll(List.of(resend, resend));
      for (var response : responses)
        assertThat(response.get().get("id")).isEqualTo(first.get("id"));
    }
    assertThat(
            jdbc.queryForObject(
                "select count(*) from notifications where message_id=?",
                Long.class,
                first.get("id").asLong()))
        .isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "select count(*) from message_mentions where message_id=?",
                Long.class,
                first.get("id").asLong()))
        .isEqualTo(1);
    team.admin.call(
        "POST",
        "/issues/" + issue + "/messages",
        Map.of(
            "body",
            "@Member please check",
            "clientMessageId",
            clientId,
            "mentionedUserIds",
            List.of()),
        409);
    long before =
        jdbc.queryForObject(
            "select count(*) from task_messages where issue_id=?", Long.class, issue);
    team.admin.call(
        "POST",
        "/issues/" + issue + "/messages",
        Map.of(
            "body",
            "Unauthorized mention",
            "clientMessageId",
            UUID.randomUUID().toString(),
            "mentionedUserIds",
            List.of(team.outsider.id)),
        403);
    assertThat(
            jdbc.queryForObject(
                "select count(*) from task_messages where issue_id=?", Long.class, issue))
        .isEqualTo(before);
    JsonNode inbox = team.member.call("GET", "/notifications?kind=MENTION", null, 200);
    assertThat(inbox.size()).isEqualTo(1);
    team.outsider.call(
        "POST", "/notifications/" + inbox.get(0).get("id").asLong() + "/read", null, 200);
    assertThat(
            team.member
                .call("GET", "/notifications?kind=MENTION", null, 200)
                .get(0)
                .get("readAt")
                .isNull())
        .isTrue();
    team.member.call(
        "POST", "/notifications/" + inbox.get(0).get("id").asLong() + "/read", null, 200);
    assertThat(
            team.member
                .call("GET", "/notifications?kind=MENTION", null, 200)
                .get(0)
                .get("readAt")
                .isNull())
        .isFalse();
    team.admin.call(
        "PATCH", "/issues/" + issue, input("Transfer back", null, team.admin.id, "READY", 0), 200);
    team.admin.call("DELETE", "/issues/" + issue + "/members/" + team.member.id, null, 200);
    JsonNode masked = team.member.call("GET", "/notifications?kind=MENTION", null, 200).get(0);
    assertThat(masked.get("accessible").asBoolean()).isFalse();
    assertThat(masked.get("title").asText()).isEqualTo("资源不可访问");
    assertThat(masked.get("excerpt").asText()).isEmpty();
    assertThat(masked.get("issueId").isNull()).isTrue();
    team.member.call(
        "GET", "/issues/" + issue + "/messages/" + first.get("id").asLong(), null, 403);
    team.member.call("GET", "/issues/" + issue + "/activities", null, 403);
  }

  @Test
  void activitiesAndNotificationsCommitOrRollbackWithBusinessWrites() throws Exception {
    Team team = team();
    long before =
        jdbc.queryForObject(
            "select count(*) from activity_records where project_id=?", Long.class, team.project);
    assertThatThrownBy(
            () ->
                new TransactionTemplate(transactions)
                    .execute(
                        status -> {
                          tasks.create(
                              team.admin.id,
                              team.project,
                              new TaskService.Input(
                                  "Rollback",
                                  "",
                                  "",
                                  Status.READY,
                                  team.member.id,
                                  "",
                                  null,
                                  null));
                          throw new IllegalStateException("transaction aborted");
                        }))
        .isInstanceOf(IllegalStateException.class);
    assertThat(
            jdbc.queryForObject(
                "select count(*) from issues where project_id=?", Long.class, team.project))
        .isZero();
    assertThat(
            jdbc.queryForObject(
                "select count(*) from activity_records where project_id=?",
                Long.class,
                team.project))
        .isEqualTo(before);
    assertThat(team.member.call("GET", "/notifications", null, 200).size()).isZero();
    String issue =
        id(
            team.admin.call(
                "POST",
                "/projects/" + team.project + "/issues",
                input("Tracked", null, team.member.id, "READY", 0),
                200));
    team.admin.call(
        "PATCH",
        "/issues/" + issue,
        input("Tracked edited", null, team.member.id, "IN_REVIEW", 0),
        200);
    long activityCount =
        jdbc.queryForObject(
            "select count(*) from activity_records where issue_id=?", Long.class, issue);
    team.admin.call(
        "PATCH", "/issues/" + issue, input("Stale", null, team.member.id, "READY", 0), 409);
    assertThat(
            jdbc.queryForObject(
                "select count(*) from activity_records where issue_id=?", Long.class, issue))
        .isEqualTo(activityCount);
    JsonNode history = team.member.call("GET", "/issues/" + issue + "/activities", null, 200);
    assertThat(history.get(0).get("changes").size()).isEqualTo(2);
    team.member.call("GET", "/projects/" + team.project + "/activities", null, 403);
    long cutoff = team.member.call("GET", "/notifications", null, 200).get(0).get("id").asLong();
    team.admin.call(
        "POST",
        "/issues/" + issue + "/messages",
        Map.of(
            "body",
            "new mention",
            "clientMessageId",
            UUID.randomUUID().toString(),
            "mentionedUserIds",
            List.of(team.member.id)),
        200);
    team.member.call("POST", "/notifications/read-all", Map.of("upTo", cutoff), 200);
    assertThat(team.member.call("GET", "/notifications?unread=true", null, 200).size())
        .isEqualTo(1);
  }

  @Test
  void archivedFamiliesRequireOrderedRestoreAndKeepHistory() throws Exception {
    Team team = team();
    String root =
        id(
            team.admin.call(
                "POST",
                "/projects/" + team.project + "/issues",
                input("Parent", null, team.admin.id, "READY", 0),
                200));
    String child =
        id(
            team.admin.call(
                "POST",
                "/projects/" + team.project + "/issues",
                input("Child", root, team.member.id, "READY", 0),
                200));
    team.admin.call(
        "POST",
        "/issues/" + child + "/messages",
        Map.of("body", "History stays", "clientMessageId", UUID.randomUUID().toString()),
        200);
    team.admin.call("DELETE", "/issues/" + root + "?version=0", null, 409);
    team.admin.call("DELETE", "/issues/" + child + "?version=0", null, 400);
    team.admin.call("DELETE", "/issues/" + child + "?version=0&reason=Cancelled", null, 200);
    team.member.call("GET", "/projects/" + team.project + "/archived-issues", null, 403);
    team.member.call("GET", "/archives/issues/" + child, null, 403);
    team.admin.call(
        "PATCH", "/issues/" + root, input("Parent done", null, team.admin.id, "DONE", 0), 200);
    team.admin.call("POST", "/archives/issues/" + child + "/restore", Map.of("version", 1), 409);
    team.admin.call(
        "PATCH", "/issues/" + root, input("Parent reopened", null, team.admin.id, "READY", 1), 200);
    team.admin.call("DELETE", "/issues/" + root + "?version=2", null, 200);
    team.admin.call("POST", "/archives/issues/" + child + "/restore", Map.of("version", 1), 409);
    team.admin.call("POST", "/archives/issues/" + root + "/restore", Map.of("version", 3), 200);
    team.admin.call("POST", "/archives/issues/" + child + "/restore", Map.of("version", 1), 200);
    assertThat(
            team.member
                .call("GET", "/issues/" + child + "/messages", null, 200)
                .get(0)
                .get("body")
                .asText())
        .isEqualTo("History stays");
    assertThat(
            team.admin
                .call("GET", "/issues/" + child + "/activities", null, 200)
                .get(0)
                .get("action")
                .asText())
        .isEqualTo("TASK_RESTORED");
    team.admin.call("POST", "/archives/issues/" + child + "/restore", Map.of("version", 1), 409);
    team.admin.call(
        "PATCH", "/issues/" + child, input("Child done", root, team.member.id, "DONE", 2), 200);
    team.admin.call(
        "POST",
        "/issues/" + root + "/accept",
        Map.of("version", 4, "note", "Accepted evidence"),
        200);
    team.admin.call(
        "PATCH", "/issues/" + root, input("Metadata edit", null, team.admin.id, "DONE", 5), 200);
    assertThat(team.admin.call("GET", "/issues/" + root, null, 200).get("acceptanceNote").asText())
        .isEqualTo("Accepted evidence");
    team.admin.call("DELETE", "/projects/" + team.project + "?reason=Finished", null, 200);
    team.member.call("GET", "/archives/projects/" + team.project, null, 403);
    JsonNode project = team.admin.call("GET", "/archives/projects/" + team.project, null, 200);
    assertThat(project.get("resource").get("archivedBy").asText()).isEqualTo(team.admin.id);
    long version = project.get("resource").get("version").asLong();
    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
      Callable<Integer> restore =
          () ->
              team.admin.status(
                  "POST",
                  "/archives/projects/" + team.project + "/restore",
                  Map.of("version", version));
      var results = executor.invokeAll(List.of(restore, restore));
      assertThat(List.of(results.get(0).get(), results.get(1).get()))
          .containsExactlyInAnyOrder(200, 409);
    }
  }

  @Test
  void selfSubmittedReviewReachesAdminAndRestoreRequiresCurrentAssignee() throws Exception {
    Team team = team();
    String issue =
        id(
            team.member.call(
                "POST",
                "/projects/" + team.project + "/issues",
                input("Self submitted", null, team.member.id, "READY", 0),
                200));
    team.member.call(
        "PATCH",
        "/issues/" + issue,
        input("Self submitted", null, team.member.id, "IN_REVIEW", 0),
        200);
    JsonNode reminder = team.admin.call("GET", "/notifications?kind=REVIEW_REQUESTED", null, 200);
    assertThat(reminder.size()).isEqualTo(1);
    assertThat(reminder.get(0).get("workspaceName").asText()).isEqualTo("Engagement Team");
    assertThat(reminder.get(0).get("projectName").asText()).isEqualTo("Project");
    JsonNode count = team.admin.call("GET", "/notifications/count", null, 200);
    assertThat(count.get("latestId").asLong()).isEqualTo(reminder.get(0).get("id").asLong());
    team.admin.call("DELETE", "/issues/" + issue + "?version=1&reason=Paused", null, 200);
    assertThat(
            team.admin
                .call("GET", "/archives/issues/" + issue, null, 200)
                .get("resource")
                .get("archivedByName")
                .asText())
        .isEqualTo("Admin");
    team.admin.call(
        "DELETE", "/projects/" + team.project + "/members/" + team.member.id, null, 200);
    team.admin.call("POST", "/archives/issues/" + issue + "/restore", Map.of("version", 2), 400);
    team.admin.call(
        "POST",
        "/archives/issues/" + issue + "/restore",
        Map.of("version", 2, "assigneeId", team.admin.id),
        200);
    team.member.call("GET", "/issues/" + issue, null, 403);
    team.admin.call(
        "POST",
        "/projects/" + team.project + "/members",
        Map.of("userId", team.member.id, "role", "MEMBER"),
        200);
    team.member.call("GET", "/issues/" + issue, null, 403);
  }

  @Test
  void readPositionsNeverMoveBackwardsAndMessagesCanBeLocatedBeyondFirstPage() throws Exception {
    Team team = team();
    String issue =
        id(
            team.admin.call(
                "POST",
                "/projects/" + team.project + "/issues",
                input("History", null, team.member.id, "READY", 0),
                200));
    List<Long> ids = new ArrayList<>();
    for (int index = 0; index < 55; index++)
      ids.add(
          team.admin
              .call(
                  "POST",
                  "/issues/" + issue + "/messages",
                  Map.of(
                      "body", "Message " + index, "clientMessageId", UUID.randomUUID().toString()),
                  200)
              .get("id")
              .asLong());
    assertThat(
            team.member
                .call("GET", "/projects/" + team.project + "/unread-tasks", null, 200)
                .get(0)
                .get("unreadCount")
                .asLong())
        .isEqualTo(55);
    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
      Callable<Integer> newest =
          () ->
              team.member.status(
                  "POST", "/issues/" + issue + "/read-position", Map.of("messageId", ids.get(54)));
      Callable<Integer> oldest =
          () ->
              team.member.status(
                  "POST", "/issues/" + issue + "/read-position", Map.of("messageId", ids.get(0)));
      var responses = executor.invokeAll(List.of(newest, oldest));
      for (var response : responses) assertThat(response.get()).isEqualTo(200);
    }
    team.member.call(
        "POST", "/issues/" + issue + "/read-position", Map.of("messageId", ids.get(0)), 200);
    assertThat(
            team.member
                .call("GET", "/projects/" + team.project + "/unread-tasks", null, 200)
                .get(0)
                .get("unreadCount")
                .asLong())
        .isZero();
    JsonNode located =
        team.member.call("GET", "/issues/" + issue + "/messages/" + ids.get(0), null, 200);
    assertThat(located.get("target").get("body").asText()).isEqualTo("Message 0");
    assertThat(located.get("after").size()).isEqualTo(20);
    String other =
        id(
            team.admin.call(
                "POST",
                "/projects/" + team.project + "/issues",
                input("Other", null, team.admin.id, "READY", 0),
                200));
    team.admin.call(
        "POST", "/issues/" + other + "/read-position", Map.of("messageId", ids.get(0)), 400);
    team.member.call("GET", "/issues/" + other + "/messages/" + ids.get(0), null, 403);
  }

  private Team team() throws Exception {
    Client admin = register("Admin"), member = register("Member"), outsider = register("Outsider");
    String space = id(admin.call("POST", "/workspaces", Map.of("name", "Engagement Team"), 200));
    String project =
        id(
            admin.call(
                "POST",
                "/workspaces/" + space + "/projects",
                Map.of(
                    "name",
                    "Project",
                    "projectKey",
                    "TEAM",
                    "description",
                    "",
                    "repositoryUrl",
                    "",
                    "defaultBranch",
                    "main"),
                200));
    String invite =
        id(
            admin.call(
                "POST",
                "/workspaces/" + space + "/invitations",
                Map.of("email", member.email),
                200));
    member.call("POST", "/invitations/" + invite + "/accept", null, 200);
    admin.call(
        "POST",
        "/projects/" + project + "/members",
        Map.of("userId", member.id, "role", "MEMBER"),
        200);
    return new Team(admin, member, outsider, space, project);
  }

  private Map<String, Object> input(
      String title, String parent, String owner, String state, long version) {
    Map<String, Object> result = new HashMap<>();
    result.put("title", title);
    result.put("parentId", parent);
    result.put("assigneeId", owner);
    result.put("status", state);
    result.put("version", version);
    result.put("description", "");
    result.put("acceptance", "");
    result.put("branch", "");
    return result;
  }

  private String id(JsonNode node) {
    return node.get("id").asText();
  }

  private Client register(String name) throws Exception {
    Client client = new Client();
    client.email = UUID.randomUUID() + "@example.com";
    client.id =
        id(
            client.call(
                "POST",
                "/auth/register",
                Map.of("email", client.email, "displayName", name, "password", "SecurePass123!"),
                201));
    return client;
  }

  private class Client {
    String email, id;
    final HttpClient http =
        HttpClient.newBuilder()
            .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
            .build();

    HttpResponse<String> request(String method, String path, Object body) throws Exception {
      var builder =
          HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api" + path))
              .header("Content-Type", "application/json");
      if (!method.equals("GET")) {
        var token =
            http.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/auth/csrf"))
                    .GET()
                    .build(),
                HttpResponse.BodyHandlers.ofString());
        builder.header("X-XSRF-TOKEN", json.readTree(token.body()).get("token").asText());
      }
      return http.send(
          builder
              .method(
                  method,
                  body == null
                      ? HttpRequest.BodyPublishers.noBody()
                      : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)))
              .build(),
          HttpResponse.BodyHandlers.ofString());
    }

    int status(String method, String path, Object body) throws Exception {
      return request(method, path, body).statusCode();
    }

    JsonNode call(String method, String path, Object body, int expected) throws Exception {
      var response = request(method, path, body);
      assertThat(response.statusCode())
          .as(method + " " + path + " " + response.body())
          .isEqualTo(expected);
      return response.body().isBlank() ? json.nullNode() : json.readTree(response.body());
    }
  }
}
