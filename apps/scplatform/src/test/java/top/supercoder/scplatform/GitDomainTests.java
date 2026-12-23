package top.supercoder.scplatform;

import static org.assertj.core.api.Assertions.*;

import java.net.URI;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import top.supercoder.scplatform.git.domain.GitNames;
import top.supercoder.scplatform.git.infrastructure.EncryptedGitSecrets;
import top.supercoder.scplatform.git.infrastructure.GitProperties;
import top.supercoder.scplatform.shared.domain.BusinessException;

class GitDomainTests {
  @ParameterizedTest
  @ValueSource(strings = {"main", "issue/WEB-123", "feature/中文任务", "release/2026.12"})
  void acceptsValidBranchNames(String branch) {
    assertThat(GitNames.branch(branch)).isEqualTo(branch);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "-branch",
        "a..b",
        "a@{b",
        ".hidden",
        "a/.hidden",
        "branch.lock",
        "a//b",
        "a/",
        "a.",
        "a b",
        "a:b",
        "a?b",
        "a\\b",
        "@"
      })
  void refusesInvalidBranchNames(String branch) {
    assertThatThrownBy(() -> GitNames.branch(branch)).isInstanceOf(BusinessException.class);
  }

  @Test
  void repositoryOnlyAcceptsGithubHttpsWithoutEmbeddedCredentialsOrQuery() {
    assertThat(GitNames.repository("https://github.com/team/project.git"))
        .isEqualTo("team/project");
    for (String url :
        new String[] {
          "http://github.com/team/project",
          "https://evil.example/team/project",
          "https://secret@github.com/team/project",
          "https://github.com/team/project?token=secret",
          "https://github.com/team/project#fragment",
          "https://github.com/team/.."
        }) {
      assertThatThrownBy(() -> GitNames.repository(url)).isInstanceOf(BusinessException.class);
    }
  }

  @Test
  void credentialsAreEncryptedAndBoundToTheProjectAndOriginalKey() {
    String key = Base64.getEncoder().encodeToString(new byte[32]);
    var secrets =
        new EncryptedGitSecrets(new GitProperties(key, URI.create("https://api.github.com")));
    String encrypted = secrets.encrypt("github_pat_fixture", "project-a");
    assertThat(encrypted).doesNotContain("github_pat_fixture");
    assertThat(secrets.encrypt("github_pat_fixture", "project-a")).isNotEqualTo(encrypted);
    assertThat(secrets.decrypt(encrypted, "project-a")).isEqualTo("github_pat_fixture");
    assertThatThrownBy(() -> secrets.decrypt(encrypted, "project-b"))
        .isInstanceOf(BusinessException.class);
    var unconfigured =
        new EncryptedGitSecrets(new GitProperties("", URI.create("https://api.github.com")));
    assertThatThrownBy(() -> unconfigured.encrypt("fixture", "project-a"))
        .isInstanceOf(BusinessException.class);
  }
}
