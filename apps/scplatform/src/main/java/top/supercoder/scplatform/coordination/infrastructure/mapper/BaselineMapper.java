package top.supercoder.scplatform.coordination.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import top.supercoder.scplatform.coordination.infrastructure.data.BaselineDO;

@Mapper
public interface BaselineMapper extends BaseMapper<BaselineDO> {}
