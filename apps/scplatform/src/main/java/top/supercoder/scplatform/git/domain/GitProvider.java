package top.supercoder.scplatform.git.domain;

import java.util.Optional;

public interface GitProvider {
  record RepositoryInfo(String id, String fullName, String defaultBranch) {}

  RepositoryInfo inspect(String fullName, String token);

  Optional<String> branchSha(String fullName, String branch, String token);

  void createBranch(String fullName, String branch, String sha, String token);
}
