package com.campus.space.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 门锁状态变更历史（lock_status_history）。 */
@Mapper
public interface LockStatusHistoryMapper {

    @Insert("INSERT INTO lock_status_history (device_id, room_id, previous_status, new_status, operator_id, reason) "
            + "VALUES (#{deviceId}, #{roomId}, #{previousStatus}, #{newStatus}, #{operatorId}, #{reason})")
    int insert(@Param("deviceId") Long deviceId, @Param("roomId") Long roomId,
               @Param("previousStatus") String previousStatus, @Param("newStatus") String newStatus,
               @Param("operatorId") Long operatorId, @Param("reason") String reason);
}
