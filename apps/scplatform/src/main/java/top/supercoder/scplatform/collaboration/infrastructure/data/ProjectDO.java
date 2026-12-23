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
@TableName("projects")
public class ProjectDO {
  @TableId(type = IdType.INPUT)
  private String id;

  private String workspaceId;

  private String name;

  private String projectKey;

  private String description;

  private String repositoryUrl;

  private String defaultBranch;

  private Long issueCounter;

  private Boolean archived;

  private String createdAt;
}
