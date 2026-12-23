package top.supercoder.scplatform.task.infrastructure.data;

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
@TableName("task_messages")
public class MessageDO {
  @TableId(type = IdType.AUTO)
  private Long id;

  private String issueId;

  private String authorId;

  private String clientMessageId;

  private String body;

  private String createdAt;
}
