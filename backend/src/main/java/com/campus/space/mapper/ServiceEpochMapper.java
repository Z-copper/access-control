package com.campus.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.space.pojo.ServiceEpoch;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/** 服务运行轮次数据访问。 */
@Mapper
public interface ServiceEpochMapper extends BaseMapper<ServiceEpoch> {

    @Select("SELECT * FROM service_epoch WHERE status = 'RUNNING' ORDER BY id LIMIT 1")
    ServiceEpoch selectRunning();
}
