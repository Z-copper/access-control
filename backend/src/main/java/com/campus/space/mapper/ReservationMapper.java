package com.campus.space.mapper;

import com.campus.space.pojo.Occupancy;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/** 预约占用查询（只读，供时段看板使用）。 */
@Mapper
public interface ReservationMapper {

    @Select("SELECT start_at AS startAt, occupancy_end_at AS occupancyEndAt FROM reservation "
            + "WHERE room_id = #{roomId} "
            + "AND status IN ('PENDING','IN_USE','REVIEW','COMPLETED') "
            + "AND occupancy_end_at > #{rangeStart} AND start_at < #{rangeEnd}")
    List<Occupancy> selectOccupancy(@Param("roomId") Long roomId,
                                    @Param("rangeStart") LocalDateTime rangeStart,
                                    @Param("rangeEnd") LocalDateTime rangeEnd);
}
