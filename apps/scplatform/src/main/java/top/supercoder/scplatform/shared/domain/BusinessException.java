package top.supercoder.scplatform.shared.domain;

public final class BusinessException extends RuntimeException {
  public enum Kind {
    INVALID,
    UNAUTHORIZED,
    FORBIDDEN,
    NOT_FOUND,
    CONFLICT
  }

  private final Kind kind;

  public BusinessException(Kind kind, String message) {
    super(message);
    this.kind = kind;
  }

  public Kind kind() {
    return kind;
  }

  public static BusinessException invalid(String message) {
    return new BusinessException(Kind.INVALID, message);
  }

  public static BusinessException forbidden() {
    return new BusinessException(Kind.FORBIDDEN, "没有访问或操作此资源的权限");
  }

  public static BusinessException missing() {
    return new BusinessException(Kind.NOT_FOUND, "资源不存在或已归档");
  }

  public static BusinessException conflict(String message) {
    return new BusinessException(Kind.CONFLICT, message);
  }
}
