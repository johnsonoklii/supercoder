package top.supercoder.scplatform.collaboration.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import top.supercoder.scplatform.collaboration.domain.Collaboration.Member;
import top.supercoder.scplatform.collaboration.domain.Collaboration.Project;
import top.supercoder.scplatform.collaboration.domain.Collaboration.Role;
import top.supercoder.scplatform.collaboration.infrastructure.data.ProjectDO;

@Mapper
public interface ProjectMapper extends BaseMapper<ProjectDO> {
  long countGitConnections(@Param("projectId") String projectId);

  Project findIncludingArchived(@Param("id") String id, @Param("userId") String userId);

  int changeArchive(
      @Param("id") String id,
      @Param("archived") boolean archived,
      @Param("actorId") String actorId,
      @Param("reason") String reason,
      @Param("timestamp") String timestamp);

  List<Project> findForUser(
      @Param("workspaceId") String workspaceId, @Param("userId") String userId);

  Project findForMember(@Param("id") String id, @Param("userId") String userId);

  String lockById(@Param("id") String id);

  List<Member> findMembers(@Param("projectId") String projectId);

  int updateMemberRole(
      @Param("projectId") String projectId,
      @Param("userId") String userId,
      @Param("role") Role role);

  int insertMember(
      @Param("projectId") String projectId,
      @Param("userId") String userId,
      @Param("role") Role role);

  int deleteMember(@Param("projectId") String projectId, @Param("userId") String userId);

  long countActiveTasks(@Param("projectId") String projectId);

  long countActiveAssignments(@Param("projectId") String projectId, @Param("userId") String userId);
}
