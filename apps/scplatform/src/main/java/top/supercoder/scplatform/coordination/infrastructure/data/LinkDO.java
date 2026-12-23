package top.supercoder.scplatform.coordination.infrastructure.data;

import com.baomidou.mybatisplus.annotation.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@TableName("coordination_links")
public class LinkDO {
  @TableId(type = IdType.INPUT)
  private String id;

  private String rootId;
  private String targetProjectId;
  private String ownerId;
  private String title;
  private String brief;
  private String state;
  private String childId;
  private Long adoptedRevision;
  private String createdBy;
  private String createdAt;

  @TableField(updateStrategy = FieldStrategy.ALWAYS)
  private String activeChildId;
}
