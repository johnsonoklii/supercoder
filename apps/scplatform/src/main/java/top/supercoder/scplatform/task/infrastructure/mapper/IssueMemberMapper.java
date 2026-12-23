package top.supercoder.scplatform.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import top.supercoder.scplatform.task.domain.TaskRepository.TaskMember;
import top.supercoder.scplatform.task.infrastructure.data.IssueMemberDO;

@Mapper
public interface IssueMemberMapper extends BaseMapper<IssueMemberDO> {
  List<TaskMember> findMembers(@Param("rootIssueId") String rootIssueId);

  long countMember(@Param("rootIssueId") String rootIssueId, @Param("userId") String userId);

  int deleteMember(@Param("rootIssueId") String rootIssueId, @Param("userId") String userId);
}
