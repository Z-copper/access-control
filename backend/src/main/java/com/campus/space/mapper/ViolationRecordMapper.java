package com.campus.space.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/** 违约记录写入（同一预约同一类型唯一）。 */
@Mapper
public interface ViolationRecordMapper {

    @Insert("INSERT INTO violation_record (reservation_id, user_id, violation_type, status, occurred_at) "
            + "VALUES (#{reservationId}, #{userId}, #{violationType}, 'ACTIVE', #{occurredAt})")
    int insert(@Param("reservationId") Long reservationId, @Param("userId") Long userId,
               @Param("violationType") String violationType, @Param("occurredAt") LocalDateTime occurredAt);
}
