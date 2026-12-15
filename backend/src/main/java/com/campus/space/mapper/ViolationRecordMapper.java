package com.campus.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.space.pojo.ViolationRecord;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

/** 违约记录数据访问（同一预约同一类型唯一）。 */
@Mapper
public interface ViolationRecordMapper extends BaseMapper<ViolationRecord> {

    @Insert("INSERT INTO violation_record (reservation_id, user_id, violation_type, status, occurred_at) "
            + "VALUES (#{reservationId}, #{userId}, #{violationType}, 'ACTIVE', #{occurredAt})")
    int insert(@Param("reservationId") Long reservationId, @Param("userId") Long userId,
               @Param("violationType") String violationType, @Param("occurredAt") LocalDateTime occurredAt);

    @Select("SELECT * FROM violation_record WHERE id = #{id} FOR UPDATE")
    ViolationRecord selectByIdForUpdate(@Param("id") Long id);
}
