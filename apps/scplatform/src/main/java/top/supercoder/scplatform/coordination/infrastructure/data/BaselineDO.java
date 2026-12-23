package top.supercoder.scplatform.coordination.infrastructure.data;

import com.baomidou.mybatisplus.annotation.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@TableName("coordination_baselines")
public class BaselineDO {
  @TableId(type = IdType.INPUT)
  private String id;

  private String rootId;
  private Long revision;
  private String requirements;
  private String protocol;
  private String acceptance;
  private String createdBy;
  private String createdAt;
}
