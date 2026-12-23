package top.supercoder.scplatform.git.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import top.supercoder.scplatform.git.infrastructure.data.GitConnectionDO;

@Mapper
public interface GitConnectionMapper extends BaseMapper<GitConnectionDO> {}
