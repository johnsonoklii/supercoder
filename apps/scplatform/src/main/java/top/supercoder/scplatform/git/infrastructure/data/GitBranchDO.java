package top.supercoder.scplatform.git.infrastructure.data;

import com.baomidou.mybatisplus.annotation.*;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@TableName("issue_git_branches")
public class GitBranchDO {
  @TableId(type = IdType.INPUT)
  private String issueId;

  private String projectId;
  private String repositoryId;
  private String fullName;
  private String branch;
  private String baseBranch;
  private String baseSha;
  private String state;
  private String error;
  private Boolean creationAttempted;
  private String attemptId;
  private Long leaseUntil;
  private String createdBy;
  private String updatedAt;
}
