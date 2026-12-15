package com.campus.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.space.pojo.ReservationReview;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/** 预约人工复核数据访问（同一预约最多一个未关闭复核）。 */
@Mapper
public interface ReservationReviewMapper extends BaseMapper<ReservationReview> {

    @Insert("INSERT INTO reservation_review (reservation_id, reason_code, status) "
            + "VALUES (#{reservationId}, #{reasonCode}, 'OPEN')")
    int insertOpen(@Param("reservationId") Long reservationId, @Param("reasonCode") String reasonCode);

    @Select("SELECT * FROM reservation_review WHERE id = #{id} FOR UPDATE")
    ReservationReview selectByIdForUpdate(@Param("id") Long id);
}
