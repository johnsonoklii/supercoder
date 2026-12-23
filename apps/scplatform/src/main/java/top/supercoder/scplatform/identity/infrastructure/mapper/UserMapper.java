package top.supercoder.scplatform.identity.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import top.supercoder.scplatform.identity.infrastructure.data.UserDO;

@Mapper
public interface UserMapper extends BaseMapper<UserDO> {}
