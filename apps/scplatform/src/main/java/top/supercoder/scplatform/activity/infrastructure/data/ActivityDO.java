package top.supercoder.scplatform.activity.infrastructure.data;

import com.baomidou.mybatisplus.annotation.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@TableName("activity_records")
public class ActivityDO {
  @TableId(type = IdType.AUTO)
  private Long id;

  private String workspaceId;
  private String projectId;
  private String issueId;
  private String actorId;

  @TableField(exist = false)
  private String actorName;

  private String action;
  private String subjectId;

  @TableField(exist = false)
  private String subjectName;

  private String detail;
  private String changes;
  private String createdAt;
}
