package top.supercoder.scplatform.notification.infrastructure.data;

import com.baomidou.mybatisplus.annotation.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@TableName("notifications")
public class NotificationDO {
  @TableId(type = IdType.AUTO)
  private Long id;

  private String recipientId;
  private Long activityId;
  private Long messageId;
  private String kind;
  private String createdAt;
  private String readAt;
}
