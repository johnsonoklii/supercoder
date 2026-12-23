package top.supercoder.scplatform.collaboration.infrastructure.data;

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
@TableName("workspaces")
public class WorkspaceDO {
  @TableId(type = IdType.INPUT)
  private String id;

  private String name;

  private String createdBy;

  private String createdAt;
}
