package top.supercoder.scplatform.identity.domain;

import java.util.Locale;
import top.supercoder.scplatform.shared.domain.BusinessException;

public record Email(String value) {
  public Email {
    value = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    if (value.length() > 254 || !value.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
      throw BusinessException.invalid("请输入有效的邮箱地址");
    }
  }
}
