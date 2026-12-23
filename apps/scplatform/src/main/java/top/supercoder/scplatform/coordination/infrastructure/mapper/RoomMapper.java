package top.supercoder.scplatform.coordination.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.*;
import top.supercoder.scplatform.coordination.domain.Coordination.*;
import top.supercoder.scplatform.coordination.infrastructure.data.RoomDO;

@Mapper
public interface RoomMapper extends BaseMapper<RoomDO> {
  List<Summary> rooms(@Param("workspaceId") String workspaceId, @Param("userId") String userId);

  List<Invitation> invitations(
      @Param("workspaceId") String workspaceId, @Param("userId") String userId);

  long countReaders(@Param("rootId") String rootId, @Param("userId") String userId);

  Target target(
      @Param("workspaceId") String workspaceId,
      @Param("projectKey") String projectKey,
      @Param("ownerEmail") String ownerEmail);

  List<Member> managers(@Param("rootId") String rootId);

  List<Member> participants(@Param("rootId") String rootId);

  long countEligibleOwner(@Param("link") Link link);

  long countChildReaders(@Param("childId") String childId, @Param("userId") String userId);

  List<Event> events(@Param("rootId") String rootId, @Param("before") long before);

  int event(
      @Param("rootId") String rootId,
      @Param("actorId") String actorId,
      @Param("detail") String detail,
      @Param("timestamp") String timestamp);

  List<Notice> notices(@Param("workspaceId") String workspaceId, @Param("userId") String userId);
}
