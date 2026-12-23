package top.supercoder.scplatform.identity.domain;

import java.util.Optional;

public interface UserRepository {
  Optional<User> findByEmail(String email);

  Optional<User> findById(String id);

  void save(User user);
}
