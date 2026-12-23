package top.supercoder.scplatform.coordination.infrastructure.data;

import com.baomidou.mybatisplus.annotation.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@TableName("coordination_rooms")
public class RoomDO {
  @TableId(type = IdType.INPUT)
  private String issueId;

  private String workspaceId;
  private Long revision;
  private Long publishedRevision;
}
