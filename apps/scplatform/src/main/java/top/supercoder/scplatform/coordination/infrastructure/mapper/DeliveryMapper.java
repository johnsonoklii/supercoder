package top.supercoder.scplatform.coordination.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.util.List;
import org.apache.ibatis.annotations.*;
import top.supercoder.scplatform.coordination.infrastructure.data.DeliveryDO;

@Mapper
public interface DeliveryMapper extends BaseMapper<DeliveryDO> {
  List<DeliveryDO> forRoot(@Param("rootId") String rootId);
}
