package com.campus.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.space.pojo.ApiIdempotency;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 幂等记录数据访问。 */
@Mapper
public interface ApiIdempotencyMapper extends BaseMapper<ApiIdempotency> {

    @Select("SELECT * FROM api_idempotency WHERE actor_type = #{actorType} AND actor_id = #{actorId} "
            + "AND operation = #{operation} AND idempotency_key = #{key} FOR UPDATE")
    ApiIdempotency selectForUpdate(@Param("actorType") String actorType, @Param("actorId") String actorId,
                                   @Param("operation") String operation, @Param("key") String key);
}
