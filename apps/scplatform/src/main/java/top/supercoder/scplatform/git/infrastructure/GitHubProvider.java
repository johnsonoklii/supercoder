package top.supercoder.scplatform.git.infrastructure;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import top.supercoder.scplatform.git.domain.GitProvider;
import top.supercoder.scplatform.git.domain.GitProviderException;

@Component
public class GitHubProvider implements GitProvider {
  private final URI base;
  private final ObjectMapper json;
  private final HttpClient http =
      HttpClient.newBuilder()
          .connectTimeout(Duration.ofSeconds(5))
          .followRedirects(HttpClient.Redirect.NEVER)
          .build();

  public GitHubProvider(GitProperties properties, ObjectMapper json) {
    this.base = properties.githubApiUrl();
    this.json = json;
  }

  public RepositoryInfo inspect(String fullName, String token) {
    JsonNode data = request("GET", "/repos/" + fullName, token, null, false).orElseThrow();
    if (!data.path("permissions").path("push").asBoolean(false))
      throw new GitProviderException("该 Token 对仓库没有写入权限，请授权 Contents 读写权限", false);
    String id = data.path("id").asString();
    String canonical = data.path("full_name").asString();
    if (id.isBlank() || !canonical.matches("[A-Za-z0-9-]+/[A-Za-z0-9_.-]+"))
      throw new GitProviderException("GitHub 返回的仓库信息无效", false);
    return new RepositoryInfo(id, canonical, data.path("default_branch").asString());
  }

  public Optional<String> branchSha(String fullName, String branch, String token) {
    return request(
            "GET", "/repos/" + fullName + "/git/ref/heads/" + encode(branch), token, null, true)
        .map(
            data -> {
              String sha = data.path("object").path("sha").asString();
              if (!sha.matches("[a-fA-F0-9]{40,64}"))
                throw new GitProviderException("GitHub 返回的分支提交信息无效", false);
              return sha;
            });
  }

  public void createBranch(String fullName, String branch, String sha, String token) {
    request(
        "POST",
        "/repos/" + fullName + "/git/refs",
        token,
        Map.of("ref", "refs/heads/" + branch, "sha", sha),
        false);
  }

  private Optional<JsonNode> request(
      String method, String path, String token, Object body, boolean missingAllowed) {
    boolean write = method.equals("POST");
    try {
      HttpRequest.Builder builder =
          HttpRequest.newBuilder(URI.create(base.toString().replaceFirst("/$", "") + path))
              .timeout(Duration.ofSeconds(12))
              .header("Authorization", "Bearer " + token)
              .header("Accept", "application/vnd.github+json")
              .header("X-GitHub-Api-Version", "2022-11-28")
              .header("User-Agent", "Supercoder");
      if (write)
        builder
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body)));
      else builder.GET();
      HttpResponse<String> response =
          http.send(builder.build(), HttpResponse.BodyHandlers.ofString());
      int status = response.statusCode();
      if (status == 404 && missingAllowed) return Optional.empty();
      if (status >= 200 && status < 300) return Optional.of(json.readTree(response.body()));
      String message =
          switch (status) {
            case 401 -> "GitHub Token 无效或已过期，请在项目设置中更新";
            case 403 -> "GitHub 拒绝操作，请检查 Token 的 Contents 读写权限、仓库规则或请求额度";
            case 404 -> "GitHub 仓库不存在或 Token 无权访问";
            case 409 -> "仓库尚无提交，请先在 GitHub 初始化默认分支";
            case 422 -> "分支创建被拒绝，可能已存在同名分支或不符合仓库规则；不会覆盖现有分支";
            case 429 -> "GitHub 请求过于频繁，请稍后重试";
            case 301, 302, 307, 308 -> "仓库地址已变更，请使用 GitHub 当前仓库地址重新验证";
            default -> "GitHub 服务暂时不可用，请稍后重试";
          };
      throw new GitProviderException(message, write && status >= 500);
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new GitProviderException("GitHub 请求被中断，请重试核查分支状态", write);
    } catch (IOException exception) {
      throw new GitProviderException("无法连接 GitHub，请检查网络后重试", write);
    }
  }

  private String encode(String value) {
    return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
  }
}
