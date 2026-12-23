package top.supercoder.scplatform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.transaction.PlatformTransactionManager;
import top.supercoder.scplatform.activity.application.ActivityService;
import top.supercoder.scplatform.collaboration.application.AccessService;
import top.supercoder.scplatform.git.application.GitBranchService;
import top.supercoder.scplatform.git.application.GitSecrets;
import top.supercoder.scplatform.git.domain.GitBranch;
import top.supercoder.scplatform.git.domain.GitProvider;
import top.supercoder.scplatform.git.domain.GitRepository;

class GitBranchLinkTests {
  @ParameterizedTest
  @CsvSource({
    "main, main",
    "issue/TEST-2, issue/TEST-2",
    "feature/api/TEST-3, feature/api/TEST-3",
    "feature/中文, feature/%E4%B8%AD%E6%96%87",
    "feature/C++, feature/C%2B%2B",
    "feature/task#2, feature/task%232",
    "feature/task%2F2, feature/task%252F2"
  })
  void webLinksPreserveBranchSeparatorsAndEncodeSpecialCharacters(String name, String path) {
    GitRepository repository = mock(GitRepository.class);
    when(repository.branch("issue-id"))
        .thenReturn(
            Optional.of(
                new GitBranch(
                    "issue-id",
                    "project-id",
                    "repository-id",
                    "team/repository",
                    name,
                    "main",
                    "a".repeat(40),
                    GitBranch.State.READY,
                    null,
                    true,
                    "attempt-id",
                    0,
                    "user-id",
                    "2026-12-18T00:00:00Z")));
    var service =
        new GitBranchService(
            repository,
            mock(GitProvider.class),
            mock(GitSecrets.class),
            mock(AccessService.class),
            mock(ActivityService.class),
            mock(PlatformTransactionManager.class));

    assertThat(service.get("issue-id", name).branchUrl())
        .isEqualTo("https://github.com/team/repository/tree/" + path);
  }
}
