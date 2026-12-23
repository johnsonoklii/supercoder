package top.supercoder.scplatform.shared.domain;

public final class Fields {
  private Fields() {}

  public static String text(String value, String label, int maximum, boolean required) {
    String result = value == null ? "" : value.trim();
    if (required && result.isEmpty()) throw BusinessException.invalid(label + "不能为空");
    if (result.length() > maximum)
      throw BusinessException.invalid(label + "不能超过 " + maximum + " 个字符");
    return result;
  }

  public static String optionalId(String value) {
    return value == null || value.isBlank() ? null : value;
  }
}
