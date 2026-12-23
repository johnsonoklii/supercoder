package top.supercoder.scplatform.collaboration.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import top.supercoder.scplatform.collaboration.domain.Collaboration.Invitation;
import top.supercoder.scplatform.collaboration.infrastructure.data.InvitationDO;

@Mapper
public interface InvitationMapper extends BaseMapper<InvitationDO> {
  List<Invitation> findForWorkspace(@Param("workspaceId") String workspaceId);

  List<Invitation> findPendingForEmail(@Param("email") String email);

  Invitation findDetails(@Param("id") String id);

  Invitation findByTokenHash(@Param("hash") String hash);
}
