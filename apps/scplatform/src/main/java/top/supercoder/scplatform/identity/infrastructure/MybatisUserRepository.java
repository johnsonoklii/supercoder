package top.supercoder.scplatform.identity.infrastructure;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import top.supercoder.scplatform.identity.domain.User;
import top.supercoder.scplatform.identity.domain.UserRepository;
import top.supercoder.scplatform.identity.infrastructure.data.UserDO;
import top.supercoder.scplatform.identity.infrastructure.mapper.UserMapper;

@Repository
public class MybatisUserRepository implements UserRepository {
  private final UserMapper mapper;

  public MybatisUserRepository(UserMapper mapper) {
    this.mapper = mapper;
  }

  public Optional<User> findByEmail(String email) {
    return Optional.ofNullable(
            mapper.selectOne(Wrappers.<UserDO>lambdaQuery().eq(UserDO::getEmail, email)))
        .map(this::toDomain);
  }

  public Optional<User> findById(String id) {
    return Optional.ofNullable(mapper.selectById(id)).map(this::toDomain);
  }

  public void save(User user) {
    mapper.insert(
        new UserDO(
            user.id(), user.email(), user.displayName(), user.passwordHash(), user.createdAt()));
  }

  private User toDomain(UserDO row) {
    return new User(
        row.getId(),
        row.getEmail(),
        row.getDisplayName(),
        row.getPasswordHash(),
        row.getCreatedAt());
  }
}
