package top.supercoder.scplatform.coordination.infrastructure.data;

import com.baomidou.mybatisplus.annotation.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@TableName("coordination_confirmations")
public class ConfirmationDO {
  @TableId(type = IdType.INPUT)
  private String id;

  private String baselineId;
  private String userId;
  private String confirmedAt;
}
