package top.supercoder.scplatform.git.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import top.supercoder.scplatform.git.infrastructure.data.GitBranchDO;

@Mapper
public interface GitBranchMapper extends BaseMapper<GitBranchDO> {
  List<String> pending(@Param("now") long now);

  int claim(
      @Param("issueId") String issueId,
      @Param("attemptId") String attemptId,
      @Param("now") long now,
      @Param("leaseUntil") long leaseUntil,
      @Param("timestamp") String timestamp);

  long countExecutable(@Param("issueId") String issueId, @Param("userId") String userId);
}
