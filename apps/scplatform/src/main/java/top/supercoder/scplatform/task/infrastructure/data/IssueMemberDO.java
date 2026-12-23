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
@TableName("issue_members")
public class IssueMemberDO {
  @TableId(type = IdType.AUTO)
  private Long id;

  private String rootIssueId;
  private String projectId;
  private String userId;
  private String createdAt;
}
