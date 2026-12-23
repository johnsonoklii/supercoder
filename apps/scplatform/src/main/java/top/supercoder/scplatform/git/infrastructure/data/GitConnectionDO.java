package top.supercoder.scplatform.git.infrastructure.data;

import com.baomidou.mybatisplus.annotation.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@TableName("project_git_connections")
public class GitConnectionDO {
  @TableId(type = IdType.INPUT)
  private String projectId;

  private String repositoryId;
  private String fullName;

  @TableField(updateStrategy = FieldStrategy.ALWAYS)
  private String encryptedToken;

  private Boolean autoCreate;
  private Long version;
  private String updatedBy;
  private String updatedAt;
}
