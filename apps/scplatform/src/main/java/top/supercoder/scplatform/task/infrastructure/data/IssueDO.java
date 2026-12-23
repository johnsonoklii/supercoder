package top.supercoder.scplatform.task.infrastructure.data;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@TableName("issues")
public class IssueDO {
  @TableId(type = IdType.INPUT)
  private String id;

  private String projectId;

  private Long number;

  private String parentId;

  private String title;

  private String description;

  private String acceptance;

  private String status;

  @TableField(updateStrategy = FieldStrategy.ALWAYS)
  private String assigneeId;

  private String branch;

  private String createdBy;

  @TableField(updateStrategy = FieldStrategy.ALWAYS)
  private String acceptedBy;

  @TableField(updateStrategy = FieldStrategy.ALWAYS)
  private String acceptanceNote;

  @TableField(updateStrategy = FieldStrategy.ALWAYS)
  private String acceptedAt;

  private Boolean archived;

  @Version private Long version;

  private String createdAt;

  private String updatedAt;

  private String kind;
}
