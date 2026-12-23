package top.supercoder.scplatform.coordination.infrastructure.data;

import com.baomidou.mybatisplus.annotation.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@TableName("coordination_deliveries")
public class DeliveryDO {
  @TableId(type = IdType.INPUT)
  private String id;

  private String linkId;
  private Long revision;
  private String summary;
  private String commitSha;
  private String testReport;
  private String state;
  private String reviewNote;
  private String reviewedBy;
  private String reviewedAt;
  private String createdBy;
  private String createdAt;
}
