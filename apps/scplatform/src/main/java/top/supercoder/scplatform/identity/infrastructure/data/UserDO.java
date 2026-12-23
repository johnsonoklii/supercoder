package top.supercoder.scplatform.identity.infrastructure.data;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@TableName("app_users")
public class UserDO {
  @TableId(type = IdType.INPUT)
  private String id;

  private String email;

  private String displayName;

  private String passwordHash;

  private String createdAt;
}
