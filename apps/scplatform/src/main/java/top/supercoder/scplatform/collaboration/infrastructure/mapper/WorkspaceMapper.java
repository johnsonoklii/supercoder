package top.supercoder.scplatform.collaboration.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import top.supercoder.scplatform.collaboration.domain.Collaboration.Member;
import top.supercoder.scplatform.collaboration.domain.Collaboration.Role;
import top.supercoder.scplatform.collaboration.domain.Collaboration.Workspace;
import top.supercoder.scplatform.collaboration.infrastructure.data.WorkspaceDO;

@Mapper
public interface WorkspaceMapper extends BaseMapper<WorkspaceDO> {
  List<Workspace> findForUser(@Param("userId") String userId);

  Workspace findForMember(@Param("id") String id, @Param("userId") String userId);

  String lockById(@Param("id") String id);

  List<Member> findMembers(@Param("workspaceId") String workspaceId);

  int updateMemberRole(
      @Param("workspaceId") String workspaceId,
      @Param("userId") String userId,
      @Param("role") Role role);

  int insertMember(
      @Param("workspaceId") String workspaceId,
      @Param("userId") String userId,
      @Param("role") Role role);

  int deleteProjectMemberships(
      @Param("workspaceId") String workspaceId, @Param("userId") String userId);

  int deleteMember(@Param("workspaceId") String workspaceId, @Param("userId") String userId);

  long countActiveAssignments(
      @Param("workspaceId") String workspaceId, @Param("userId") String userId);

  long countSoleProjectAdminRoles(
      @Param("workspaceId") String workspaceId, @Param("userId") String userId);
}
