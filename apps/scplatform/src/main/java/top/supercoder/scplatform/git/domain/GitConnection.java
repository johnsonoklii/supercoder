package top.supercoder.scplatform.git.domain;

public record GitConnection(
    String projectId,
    String repositoryId,
    String fullName,
    String encryptedToken,
    boolean autoCreate,
    long version,
    String updatedBy,
    String updatedAt) {
  public boolean connected() {
    return encryptedToken != null && !encryptedToken.isBlank();
  }

  public String repositoryUrl() {
    return "https://github.com/" + fullName;
  }
}
