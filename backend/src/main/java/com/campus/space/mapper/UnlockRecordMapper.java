package com.campus.space.mapper;

import com.campus.space.vo.UnlockRecordVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 开锁记录查询（access_event 关联 access_request）。 */
@Mapper
public interface UnlockRecordMapper {

    String SELECT = "SELECT r.external_request_id AS requestId, r.room_id AS roomId, "
            + "e.event_type AS eventType, e.outcome AS outcome, e.occurred_at AS occurredAt "
            + "FROM access_event e JOIN access_request r ON r.id = e.access_request_id WHERE 1=1 ";

    String FILTERS = "<if test='reservationId != null'> AND r.reservation_id = #{reservationId} </if>"
            + "<if test='ownUserId != null'> AND r.reservation_id IN "
            + "(SELECT id FROM reservation WHERE user_id = #{ownUserId}) </if>"
            + "<if test='roomIds != null'> AND r.room_id IN "
            + "<foreach collection='roomIds' item='rid' open='(' separator=',' close=')'>#{rid}</foreach>"
            + "</if>";

    @Select("<script>" + SELECT + FILTERS
            + " ORDER BY e.occurred_at DESC, e.id DESC LIMIT #{offset}, #{limit}</script>")
    List<UnlockRecordVo> selectPage(@Param("reservationId") Long reservationId,
                                    @Param("ownUserId") Long ownUserId,
                                    @Param("roomIds") List<Long> roomIds,
                                    @Param("offset") int offset, @Param("limit") int limit);

    @Select("<script>SELECT COUNT(1) FROM access_event e JOIN access_request r "
            + "ON r.id = e.access_request_id WHERE 1=1 " + FILTERS + "</script>")
    long count(@Param("reservationId") Long reservationId,
               @Param("ownUserId") Long ownUserId,
               @Param("roomIds") List<Long> roomIds);
}
