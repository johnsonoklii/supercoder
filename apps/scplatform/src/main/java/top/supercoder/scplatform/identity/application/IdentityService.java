package top.supercoder.scplatform.identity.application;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import top.supercoder.scplatform.identity.domain.*;
import top.supercoder.scplatform.shared.domain.*;

@Service
public class IdentityService {
  private final UserRepository users;
  private final PasswordEncoder passwords;
  private final String dummyHash;

  public IdentityService(UserRepository users, PasswordEncoder passwords) {
    this.users = users;
    this.passwords = passwords;
    this.dummyHash = passwords.encode(UUID.randomUUID().toString());
  }

  public record Profile(String id, String email, String displayName, String createdAt) {
    static Profile from(User user) {
      return new Profile(user.id(), user.email(), user.displayName(), user.createdAt());
    }
  }

  @Transactional
  public Profile register(String rawEmail, String password, String displayName) {
    Email email = new Email(rawEmail);
    String name = Fields.text(displayName, "姓名", 80, true);
    if (password == null
        || password.length() < 10
        || password.getBytes(StandardCharsets.UTF_8).length > 72) {
      throw BusinessException.invalid("密码至少 10 个字符，且不超过 72 字节");
    }
    if (users.findByEmail(email.value()).isPresent()) throw BusinessException.conflict("该邮箱已经注册");
    User user =
        new User(
            UUID.randomUUID().toString(),
            email.value(),
            name,
            passwords.encode(password),
            Instant.now().toString());
    users.save(user);
    return Profile.from(user);
  }

  @Transactional(readOnly = true)
  public Profile login(String rawEmail, String password) {
    var user = users.findByEmail(new Email(rawEmail).value());
    String hash = user.map(User::passwordHash).orElse(dummyHash);
    boolean valid =
        password != null
            && password.getBytes(StandardCharsets.UTF_8).length <= 72
            && passwords.matches(password, hash);
    if (!valid || user.isEmpty())
      throw new BusinessException(BusinessException.Kind.UNAUTHORIZED, "邮箱或密码不正确");
    return Profile.from(user.orElseThrow());
  }

  @Transactional(readOnly = true)
  public Profile profile(String id) {
    return Profile.from(users.findById(id).orElseThrow(BusinessException::missing));
  }
}
