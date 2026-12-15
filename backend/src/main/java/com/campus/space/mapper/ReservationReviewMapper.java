package com.campus.space.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 预约人工复核写入（OPEN 记录唯一）。 */
@Mapper
public interface ReservationReviewMapper {

    @Insert("INSERT INTO reservation_review (reservation_id, reason_code, status) "
            + "VALUES (#{reservationId}, #{reasonCode}, 'OPEN')")
    int insertOpen(@Param("reservationId") Long reservationId, @Param("reasonCode") String reasonCode);
}
