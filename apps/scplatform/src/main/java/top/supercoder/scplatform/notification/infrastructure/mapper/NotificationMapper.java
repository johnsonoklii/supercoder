package top.supercoder.scplatform.notification.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.*;
import top.supercoder.scplatform.notification.domain.NotificationRepository.*;
import top.supercoder.scplatform.notification.infrastructure.data.NotificationDO;

@Mapper
public interface NotificationMapper extends BaseMapper<NotificationDO> {
  long latestId(@Param("userId") String userId);

  List<View> views(
      @Param("userId") String userId,
      @Param("before") long before,
      @Param("unread") boolean unread,
      @Param("kind") String kind,
      @Param("limit") int limit);

  List<String> mentions(@Param("messageId") long messageId);

  int addMention(@Param("messageId") long messageId, @Param("userId") String userId);

  String lockUser(@Param("userId") String userId);

  long messageBelongs(@Param("issueId") String issueId, @Param("messageId") long messageId);

  int advanceRead(
      @Param("userId") String userId,
      @Param("issueId") String issueId,
      @Param("messageId") long messageId);

  int insertRead(
      @Param("userId") String userId,
      @Param("issueId") String issueId,
      @Param("messageId") long messageId);

  List<UnreadTask> unreadTasks(
      @Param("userId") String userId, @Param("projectId") String projectId);
}
