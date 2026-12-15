package com.campus.space.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 读取未关闭的门锁故障记录（未到场判定时使用）。 */
@Mapper
public interface LockIncidentQueryMapper {

    @Select("SELECT COUNT(1) FROM lock_incident WHERE room_id = #{roomId} AND status = 'OPEN'")
    long countOpenByRoom(@Param("roomId") Long roomId);
}
