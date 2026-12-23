package top.supercoder.scplatform.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import top.supercoder.scplatform.task.domain.PersonalTask;
import top.supercoder.scplatform.task.domain.TaskRepository.Scope;
import top.supercoder.scplatform.task.infrastructure.data.IssueDO;

@Mapper
public interface IssueMapper extends BaseMapper<IssueDO> {
  int insertCoordinationRoom(
      @Param("issueId") String issueId, @Param("workspaceId") String workspaceId);

  long countOpenCoordinationLinks(@Param("issueId") String issueId);

  long countUnalignedCoordinationLinks(@Param("issueId") String issueId);

  List<PersonalTask> findPersonal(
      @Param("workspaceId") String workspaceId,
      @Param("userId") String userId,
      @Param("query") PersonalTask.Query query);

  int archiveDetails(
      @Param("id") String id,
      @Param("userId") String userId,
      @Param("reason") String reason,
      @Param("timestamp") String timestamp);

  int restore(
      @Param("id") String id,
      @Param("assigneeId") String assigneeId,
      @Param("timestamp") String timestamp);

  List<IssueDO> findVisible(
      @Param("projectId") String projectId,
      @Param("userId") String userId,
      @Param("projectAdmin") boolean projectAdmin,
      @Param("scope") Scope scope);

  long countFamilyAssignments(
      @Param("rootIssueId") String rootIssueId, @Param("userId") String userId);

  int incrementProjectCounter(@Param("projectId") String projectId);

  long selectProjectCounter(@Param("projectId") String projectId);
}
