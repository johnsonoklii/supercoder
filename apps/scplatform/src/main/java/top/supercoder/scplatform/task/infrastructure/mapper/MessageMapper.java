package top.supercoder.scplatform.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import top.supercoder.scplatform.task.domain.TaskRepository.Message;
import top.supercoder.scplatform.task.infrastructure.data.MessageDO;

@Mapper
public interface MessageMapper extends BaseMapper<MessageDO> {
  List<Message> findPage(
      IPage<Message> page,
      @Param("issueId") String issueId,
      @Param("before") long before,
      @Param("after") long after);

  Message findByClientId(@Param("issueId") String issueId, @Param("clientId") String clientId);

  Message findById(@Param("issueId") String issueId, @Param("messageId") long messageId);
}
