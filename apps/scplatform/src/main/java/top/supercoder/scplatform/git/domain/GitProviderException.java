package top.supercoder.scplatform.git.domain;

public final class GitProviderException extends RuntimeException {
  private final boolean uncertain;

  public GitProviderException(String message, boolean uncertain) {
    super(message);
    this.uncertain = uncertain;
  }

  public boolean uncertain() {
    return uncertain;
  }
}
