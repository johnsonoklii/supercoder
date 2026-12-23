package top.supercoder.scplatform.git.domain;

import java.net.URI;
import top.supercoder.scplatform.shared.domain.BusinessException;

public final class GitNames {
  private GitNames() {}

  public static String repository(String url) {
    try {
      URI uri = URI.create(url.trim());
      if (!"https".equals(uri.getScheme())
          || !"github.com".equalsIgnoreCase(uri.getHost())
          || uri.getUserInfo() != null
          || uri.getPort() != -1
          || uri.getQuery() != null
          || uri.getFragment() != null) {
        throw new IllegalArgumentException();
      }
      String path = uri.getPath().replaceFirst("/$", "").replaceFirst("\\.git$", "");
      if (!path.matches("/[A-Za-z0-9-]+/[A-Za-z0-9_.-]+")) throw new IllegalArgumentException();
      String name = path.substring(1);
      if (name.endsWith("/.") || name.endsWith("/..")) throw new IllegalArgumentException();
      return name;
    } catch (IllegalArgumentException | NullPointerException exception) {
      throw BusinessException.invalid("请输入 https://github.com/所有者/仓库 格式的地址");
    }
  }

  public static String branch(String value) {
    String name = value == null ? "" : value.trim();
    if (name.isEmpty()
        || name.length() > 200
        || name.equals("@")
        || name.startsWith("-")
        || name.startsWith("/")
        || name.endsWith("/")
        || name.endsWith(".")
        || name.contains("..")
        || name.contains("@{")
        || name.contains("//")) {
      throw BusinessException.invalid("开发分支名称不符合 Git 分支命名规则");
    }
    for (char character : name.toCharArray()) {
      if (character <= 32 || character == 127 || "~^:?*[\\".indexOf(character) >= 0)
        throw BusinessException.invalid("开发分支名称包含 Git 不支持的字符");
    }
    for (String part : name.split("/")) {
      if (part.startsWith(".") || part.endsWith(".lock"))
        throw BusinessException.invalid("开发分支名称不符合 Git 分支命名规则");
    }
    return name;
  }
}
