package top.supercoder.scplatform.activity.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.*;
import top.supercoder.scplatform.activity.domain.Activity.*;
import top.supercoder.scplatform.activity.infrastructure.data.ActivityDO;

@Mapper
public interface ActivityMapper extends BaseMapper<ActivityDO> {
  Resource resource(
      @Param("userId") String userId, @Param("kind") ResourceKind kind, @Param("id") String id);

  List<ActivityDO> history(
      @Param("kind") ResourceKind kind,
      @Param("id") String id,
      @Param("before") long before,
      @Param("limit") int limit);

  List<Resource> archives(
      @Param("userId") String userId,
      @Param("kind") ResourceKind kind,
      @Param("parentId") String parentId,
      @Param("before") long before,
      @Param("limit") int limit);
}
