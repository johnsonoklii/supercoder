package top.supercoder.scplatform.collaboration.infrastructure.data;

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
@TableName("invitations")
public class InvitationDO {
  @TableId(type = IdType.INPUT)
  private String id;

  private String workspaceId;

  private String email;

  private String tokenHash;

  private String createdBy;

  private String expiresAt;

  private String createdAt;

  private String acceptedAt;

  private Boolean revoked;
}
