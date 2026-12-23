package top.supercoder.scplatform;

import static org.assertj.core.api.Assertions.*;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.*;
import tools.jackson.databind.json.JsonMapper;
import top.supercoder.scplatform.git.application.GitBranchService;
import top.supercoder.scplatform.task.application.TaskService;
import top.supercoder.scplatform.task.domain.Issue.Status;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "spring.datasource.url=${TEST_DATABASE_URL:jdbc:h2:mem:git;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1}",
      "spring.datasource.username=${TEST_DATABASE_USERNAME:sa}",
      "spring.datasource.password=${TEST_DATABASE_PASSWORD:}",
      "supercoder.git.worker-enabled=false",
      "supercoder.git.credential-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
    })
class GitIntegrationTests {
  private static final String SHA = "a".repeat(40);
  private static final String TOKEN = "github_pat_test_fixture";
  private static final JsonMapper REMOTE_JSON = JsonMapper.builder().build();
  private static final Map<String, String> REFS = new ConcurrentHashMap<>();
  private static final Map<String, String> FAILURES = new ConcurrentHashMap<>();
  private static final Map<String, AtomicInteger> POSTS = new ConcurrentHashMap<>();
  private static final Map<String, CountDownLatch> ENTERED = new ConcurrentHashMap<>();
  private static final Map<String, CountDownLatch> RELEASE = new ConcurrentHashMap<>();
  private static final HttpServer REMOTE = remote();

  @Value("${local.server.port}")
  int port;

  @Autowired ObjectMapper json;
  @Autowired JdbcTemplate jdbc;
  @Autowired GitBranchService branches;
  @Autowired TaskService tasks;
  @Autowired PlatformTransactionManager transactions;

  @DynamicPropertySource
  static void remoteProperties(DynamicPropertyRegistry properties) {
    properties.add(
        "supercoder.git.github-api-url", () -> "http://127.0.0.1:" + REMOTE.getAddress().getPort());
  }

  @AfterAll
  static void stopRemote() {
    REMOTE.stop(0);
  }

  record Team(Client admin, Client member, Client outsider, String project, String repo) {}

  @Test
  void bindingIsAdminOnlyAndCredentialsAreNeverReturnedOrWrittenToActivities() throws Exception {
    Team team = team();
    team.member.call("PUT", git(team), binding(team, TOKEN, 0), 403);
    team.outsider.call("GET", git(team), null, 403);
    team.admin.call("PUT", git(team), binding(team, "readonly", 0), 400);
    var invalid = new HashMap<>(binding(team, TOKEN, 0));
    invalid.put("repositoryUrl", "http://127.0.0.1/private");
    team.admin.call("PUT", git(team), invalid, 400);
    JsonNode connected = bind(team);
    assertThat(connected.path("connected").asBoolean()).isTrue();
    assertThat(connected.toString()).doesNotContain(TOKEN).doesNotContain("encryptedToken");
    assertThat(team.member.call("GET", git(team), null, 200).toString()).doesNotContain(TOKEN);
    String encrypted =
        jdbc.queryForObject(
            "select encrypted_token from project_git_connections where project_id=?",
            String.class,
            team.project);
    assertThat(encrypted).doesNotContain(TOKEN);
    assertThat(
            team.admin
                .call("GET", "/projects/" + team.project + "/activities", null, 200)
                .toString())
        .doesNotContain(TOKEN);
    team.admin.call("PUT", git(team), binding(team, "", 1), 200);
    team.admin.call("PUT", git(team), binding(team, TOKEN, 1), 409);
    var changed = new HashMap<>(binding(team, TOKEN, 2));
    changed.put("defaultBranch", "missing");
    team.admin.call("PUT", git(team), changed, 400);
  }

  @Test
  void taskCreationEnqueuesRealBranchesAndSupportsExplicitOptOutAndSubtasks() throws Exception {
    Team team = team();
    bind(team);
    JsonNode first = create(team, "", null, null);
    String issue = first.path("id").asText();
    assertThat(first.path("branch").asText()).isEqualTo("issue/GIT-1");
    assertThat(POSTS.getOrDefault(team.repo, new AtomicInteger()).get()).isZero();
    assertThat(state(team, issue)).isEqualTo("PENDING");
    branches.process(issue);
    assertThat(state(team, issue)).isEqualTo("READY");
    assertThat(REFS.get(team.repo + ":issue/GIT-1")).isEqualTo(SHA);
    assertThat(team.member.call("GET", branch(issue), null, 200).path("branchUrl").asText())
        .isEqualTo("https://github.com/test/" + team.repo + "/tree/issue/GIT-1");
    assertThat(team.member.call("GET", branch(issue), null, 200).path("baseSha").asText())
        .isEqualTo(SHA);
    String child = create(team, "feature/child", null, issue).path("id").asText();
    branches.process(child);
    assertThat(state(team, child)).isEqualTo("READY");
    String coordinator = create(team, "", false, null).path("id").asText();
    assertThat(state(team, coordinator)).isEqualTo("UNMANAGED");
    assertThat(team.admin.call("GET", "/issues/" + coordinator, null, 200).path("branch").asText())
        .isEqualTo("issue/GIT-3");
    var disabled = new HashMap<>(binding(team, "", 1));
    disabled.put("autoCreate", false);
    team.admin.call("PUT", git(team), disabled, 200);
    String ordinary = create(team, "", null, null).path("id").asText();
    assertThat(state(team, ordinary)).isEqualTo("UNMANAGED");
    assertThat(team.admin.call("GET", "/issues/" + ordinary, null, 200).path("branch").asText())
        .isEqualTo("issue/GIT-4");
    String explicit = create(team, "feature/explicit", true, null).path("id").asText();
    branches.process(explicit);
    assertThat(state(team, explicit)).isEqualTo("READY");
  }

  @Test
  void everyTaskGetsABranchNameEvenWithoutRepositoryAuthorization() throws Exception {
    Team team = team();
    JsonNode first = create(team, null, null, null);
    assertThat(first.path("branch").asText()).isEqualTo("issue/GIT-1");
    JsonNode second = create(team, "   ", false, null);
    assertThat(second.path("branch").asText()).isEqualTo("issue/GIT-2");
    JsonNode custom = create(team, " feature/custom ", null, null);
    assertThat(custom.path("branch").asText()).isEqualTo("feature/custom");
    String child = create(team, "", null, first.path("id").asText()).path("id").asText();
    assertThat(team.admin.call("GET", "/issues/" + child, null, 200).path("branch").asText())
        .isEqualTo("issue/GIT-4");
    var edit = input(team, "", null, null);
    edit.put("version", 0);
    team.admin.call("PATCH", "/issues/" + first.path("id").asText(), edit, 200);
    assertThat(
            team.admin
                .call("GET", "/issues/" + first.path("id").asText(), null, 200)
                .path("branch")
                .asText())
        .isEqualTo("issue/GIT-1");
    team.admin.call("POST", issues(team), input(team, "invalid branch", null, null), 400);
    assertThat(team.admin.call("GET", issues(team), null, 200).size()).isEqualTo(4);
  }

  @Test
  void invalidAndReservedBranchesRollbackAndManagedNamesCannotBeEdited() throws Exception {
    Team team = team();
    bind(team);
    JsonNode first = create(team, "feature/custom", null, null);
    String issue = first.path("id").asText();
    team.admin.call("POST", issues(team), input(team, "feature/custom", null, null), 409);
    team.admin.call("POST", issues(team), input(team, "../main", null, null), 400);
    team.admin.call("POST", issues(team), input(team, "main", null, null), 400);
    assertThat(team.admin.call("GET", issues(team), null, 200).size()).isEqualTo(1);
    var edit = input(team, "feature/changed", null, null);
    edit.put("version", 0);
    team.admin.call("PATCH", "/issues/" + issue, edit, 409);
    edit.put("branch", "feature/custom");
    edit.put("title", "Updated title");
    team.admin.call("PATCH", "/issues/" + issue, edit, 200);
    var projectEdit =
        Map.of(
            "name",
            "Project",
            "description",
            "",
            "repositoryUrl",
            "https://github.com/test/other",
            "defaultBranch",
            "main");
    team.admin.call("PATCH", "/projects/" + team.project, projectEdit, 409);
    var rebind = new HashMap<>(binding(team, TOKEN, 1));
    rebind.put("repositoryUrl", "https://github.com/test/other");
    team.admin.call("PUT", git(team), rebind, 409);
  }

  @Test
  void providerFailureKeepsTheTaskAndRetryUsesTheSameReservedBranch() throws Exception {
    Team team = team();
    bind(team);
    String issue = create(team, "", null, null).path("id").asText();
    FAILURES.put(team.repo, "before");
    branches.process(issue);
    assertThat(state(team, issue)).isEqualTo("FAILED");
    assertThat(team.admin.call("GET", issues(team), null, 200).size()).isEqualTo(1);
    team.member.call("POST", branch(issue) + "/retry", null, 200);
    branches.process(issue);
    assertThat(state(team, issue)).isEqualTo("READY");
    assertThat(POSTS.get(team.repo).get()).isEqualTo(2);
    branches.process(issue);
    assertThat(POSTS.get(team.repo).get()).isEqualTo(2);
    team.admin.call("POST", branch(issue) + "/retry", null, 409);
  }

  @Test
  void uncertainCreationRequiresAdminConfirmationInsteadOfSilentlyAdoptingAnExistingBranch()
      throws Exception {
    Team team = team();
    bind(team);
    String issue = create(team, "", null, null).path("id").asText();
    FAILURES.put(team.repo, "after");
    branches.process(issue);
    assertThat(state(team, issue)).isEqualTo("FAILED");
    team.member.call("POST", branch(issue) + "/retry", null, 200);
    branches.process(issue);
    assertThat(state(team, issue)).isEqualTo("NEEDS_CONFIRMATION");
    assertThat(POSTS.get(team.repo).get()).isEqualTo(1);
    team.member.call("POST", branch(issue) + "/confirm", null, 403);
    REFS.put(team.repo + ":issue/GIT-1", "b".repeat(40));
    team.admin.call("POST", branch(issue) + "/confirm", null, 409);
    REFS.put(team.repo + ":issue/GIT-1", SHA);
    team.admin.call("POST", branch(issue) + "/confirm", null, 200);
    assertThat(state(team, issue)).isEqualTo("READY");
  }

  @Test
  void existingRemoteBranchesAreNeverOverwrittenOrAdoptedEvenAtTheSameSha() throws Exception {
    Team team = team();
    bind(team);
    REFS.put(team.repo + ":feature/existing", SHA);
    String issue = create(team, "feature/existing", null, null).path("id").asText();
    branches.process(issue);
    assertThat(state(team, issue)).isEqualTo("FAILED");
    team.admin.call("POST", branch(issue) + "/retry", null, 200);
    branches.process(issue);
    assertThat(state(team, issue)).isEqualTo("FAILED");
    assertThat(POSTS.getOrDefault(team.repo, new AtomicInteger()).get()).isZero();
    team.admin.call("POST", branch(issue) + "/confirm", null, 409);
  }

  @Test
  void disconnectAndRevokedMembershipBlockFurtherWorkAndTaskViews() throws Exception {
    Team team = team();
    bind(team);
    String issue = create(team, "", null, null).path("id").asText();
    team.outsider.call("GET", branch(issue), null, 403);
    team.admin.call("POST", git(team) + "/disconnect", Map.of("version", 1), 200);
    assertThat(
            jdbc.queryForObject(
                "select encrypted_token from project_git_connections where project_id=?",
                String.class,
                team.project))
        .isNull();
    branches.process(issue);
    assertThat(state(team, issue)).isEqualTo("FAILED");
    team.member.call("POST", branch(issue) + "/retry", null, 400);
    team.admin.call("PUT", git(team), binding(team, TOKEN, 2), 200);
    team.member.call("POST", branch(issue) + "/retry", null, 200);
    jdbc.update(
        "delete from issue_members where root_issue_id=? and user_id=?", issue, team.member.id);
    team.member.call("GET", branch(issue), null, 403);
    team.member.call("POST", branch(issue) + "/retry", null, 403);
    branches.process(issue);
    assertThat(state(team, issue)).isEqualTo("FAILED");
    assertThat(POSTS.getOrDefault(team.repo, new AtomicInteger()).get()).isZero();
    team.admin.call("POST", branch(issue) + "/retry", null, 200);
    branches.process(issue);
    assertThat(state(team, issue)).isEqualTo("READY");
  }

  @Test
  void concurrentWorkersClaimOnceAndDoNotHoldProjectLocksDuringGithubRequests() throws Exception {
    Team team = team();
    bind(team);
    String issue = create(team, "", null, null).path("id").asText();
    ENTERED.put(team.repo, new CountDownLatch(1));
    RELEASE.put(team.repo, new CountDownLatch(1));
    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
      Future<?> running = executor.submit(() -> branches.process(issue));
      assertThat(ENTERED.get(team.repo).await(10, TimeUnit.SECONDS)).isTrue();
      Future<?> duplicate = executor.submit(() -> branches.process(issue));
      duplicate.get(3, TimeUnit.SECONDS);
      Future<JsonNode> edit =
          executor.submit(
              () ->
                  team.admin.call(
                      "PATCH",
                      "/projects/" + team.project,
                      Map.of(
                          "name",
                          "Renamed during Git request",
                          "description",
                          "",
                          "repositoryUrl",
                          "https://github.com/test/" + team.repo,
                          "defaultBranch",
                          "main"),
                      200));
      edit.get(3, TimeUnit.SECONDS);
      RELEASE.get(team.repo).countDown();
      running.get(10, TimeUnit.SECONDS);
    } finally {
      RELEASE.get(team.repo).countDown();
    }
    assertThat(POSTS.get(team.repo).get()).isEqualTo(1);
    assertThat(state(team, issue)).isEqualTo("READY");
  }

  @Test
  void taskRollbackAlsoRollsBackBranchJobAndDoesNotCallGithub() throws Exception {
    Team team = team();
    bind(team);
    assertThatThrownBy(
            () ->
                new TransactionTemplate(transactions)
                    .executeWithoutResult(
                        status -> {
                          tasks.create(
                              team.admin.id,
                              team.project,
                              new TaskService.Input(
                                  "Rolled back",
                                  "",
                                  "",
                                  Status.READY,
                                  team.admin.id,
                                  "",
                                  null,
                                  null));
                          throw new IllegalStateException("rollback fixture");
                        }))
        .isInstanceOf(IllegalStateException.class);
    assertThat(
            jdbc.queryForObject(
                "select count(*) from issue_git_branches where project_id=?",
                Long.class,
                team.project))
        .isZero();
    assertThat(team.admin.call("GET", issues(team), null, 200).size()).isZero();
    assertThat(POSTS.getOrDefault(team.repo, new AtomicInteger()).get()).isZero();
  }

  private JsonNode bind(Team team) throws Exception {
    return team.admin.call("PUT", git(team), binding(team, TOKEN, 0), 200);
  }

  private String git(Team team) {
    return "/projects/" + team.project + "/git";
  }

  private String issues(Team team) {
    return "/projects/" + team.project + "/issues";
  }

  private String branch(String issue) {
    return "/issues/" + issue + "/git-branch";
  }

  private String state(Team team, String issue) throws Exception {
    return team.admin.call("GET", branch(issue), null, 200).path("state").asText();
  }

  private Map<String, Object> binding(Team team, String token, long version) {
    return Map.of(
        "repositoryUrl",
        "https://github.com/test/" + team.repo,
        "defaultBranch",
        "main",
        "token",
        token,
        "autoCreate",
        true,
        "version",
        version);
  }

  private Map<String, Object> input(Team team, String name, Boolean enabled, String parent) {
    Map<String, Object> input = new HashMap<>();
    input.put("title", "Git task");
    input.put("description", "");
    input.put("acceptance", "");
    input.put("status", "READY");
    input.put("assigneeId", team.member.id);
    input.put("branch", name);
    input.put("parentId", parent);
    if (enabled != null) input.put("createBranch", enabled);
    return input;
  }

  private JsonNode create(Team team, String name, Boolean enabled, String parent) throws Exception {
    return team.admin.call("POST", issues(team), input(team, name, enabled, parent), 200);
  }

  private Team team() throws Exception {
    Client admin = register("Admin"), member = register("Member"), outsider = register("Outsider");
    String workspace =
        admin.call("POST", "/workspaces", Map.of("name", "Git Team"), 200).path("id").asText();
    String project =
        admin
            .call(
                "POST",
                "/workspaces/" + workspace + "/projects",
                Map.of(
                    "name",
                    "Project",
                    "projectKey",
                    "GIT",
                    "description",
                    "",
                    "repositoryUrl",
                    "",
                    "defaultBranch",
                    "main"),
                200)
            .path("id")
            .asText();
    String invite =
        admin
            .call(
                "POST",
                "/workspaces/" + workspace + "/invitations",
                Map.of("email", member.email),
                200)
            .path("id")
            .asText();
    member.call("POST", "/invitations/" + invite + "/accept", null, 200);
    admin.call(
        "POST",
        "/projects/" + project + "/members",
        Map.of("userId", member.id, "role", "MEMBER"),
        200);
    return new Team(admin, member, outsider, project, "repo-" + UUID.randomUUID());
  }

  private Client register(String name) throws Exception {
    Client client = new Client();
    client.email = UUID.randomUUID() + "@example.com";
    client.id =
        client
            .call(
                "POST",
                "/auth/register",
                Map.of("email", client.email, "displayName", name, "password", "GitFixture123!"),
                201)
            .path("id")
            .asText();
    return client;
  }

  private class Client {
    String email;
    String id;
    final HttpClient http =
        HttpClient.newBuilder()
            .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
            .build();

    JsonNode call(String method, String path, Object body, int expected) throws Exception {
      var builder =
          HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api" + path))
              .header("Content-Type", "application/json");
      if (!method.equals("GET")) {
        var response =
            http.send(
                HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/auth/csrf"))
                    .GET()
                    .build(),
                HttpResponse.BodyHandlers.ofString());
        builder.header("X-XSRF-TOKEN", json.readTree(response.body()).path("token").asText());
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

  private static HttpServer remote() {
    try {
      HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
      server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
      server.createContext("/", GitIntegrationTests::handle);
      server.start();
      return server;
    } catch (IOException exception) {
      throw new ExceptionInInitializerError(exception);
    }
  }

  private static void handle(HttpExchange exchange) throws IOException {
    try {
      String[] path = exchange.getRequestURI().getPath().split("/", 5);
      String repo = path[3];
      String suffix = path.length == 5 ? path[4] : "";
      if (suffix.isEmpty()) {
        boolean push =
            !"Bearer readonly".equals(exchange.getRequestHeaders().getFirst("Authorization"));
        respond(
            exchange,
            200,
            Map.of(
                "id",
                Integer.toUnsignedString(repo.hashCode()),
                "full_name",
                "test/" + repo,
                "default_branch",
                "main",
                "permissions",
                Map.of("push", push)));
      } else if (exchange.getRequestMethod().equals("GET")) {
        String branch = suffix.substring("git/ref/heads/".length());
        String sha = branch.equals("main") ? SHA : REFS.get(repo + ":" + branch);
        respond(
            exchange,
            sha == null ? 404 : 200,
            sha == null ? Map.of("message", "not found") : Map.of("object", Map.of("sha", sha)));
      } else {
        POSTS.computeIfAbsent(repo, ignored -> new AtomicInteger()).incrementAndGet();
        if (ENTERED.containsKey(repo)) {
          ENTERED.get(repo).countDown();
          RELEASE.get(repo).await(10, TimeUnit.SECONDS);
        }
        JsonNode body = REMOTE_JSON.readTree(exchange.getRequestBody().readAllBytes());
        String mode = FAILURES.remove(repo);
        if ("before".equals(mode)) {
          respond(exchange, 503, Map.of());
          return;
        }
        String name = body.path("ref").asText().substring("refs/heads/".length());
        String existing = REFS.putIfAbsent(repo + ":" + name, body.path("sha").asText());
        respond(
            exchange,
            "after".equals(mode) ? 503 : existing == null ? 201 : 422,
            Map.of("ref", body.path("ref").asText()));
      }
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
    } finally {
      exchange.close();
    }
  }

  private static void respond(HttpExchange exchange, int status, Object body) throws IOException {
    byte[] bytes = REMOTE_JSON.writeValueAsString(body).getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().set("Content-Type", "application/json");
    exchange.sendResponseHeaders(status, bytes.length);
    exchange.getResponseBody().write(bytes);
  }
}
