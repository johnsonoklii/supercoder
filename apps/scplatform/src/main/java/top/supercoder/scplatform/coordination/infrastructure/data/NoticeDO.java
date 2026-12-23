package top.supercoder.scplatform.coordination.infrastructure.data;

import com.baomidou.mybatisplus.annotation.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@TableName("coordination_notices")
public class NoticeDO {
  @TableId(type = IdType.INPUT)
  private String id;

  private String rootId;
  private String userId;
  private String detail;
  private String createdAt;
  private String readAt;
  private String kind;
  private String linkId;
}
