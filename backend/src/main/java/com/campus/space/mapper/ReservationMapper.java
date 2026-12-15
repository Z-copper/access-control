package com.campus.space.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.space.pojo.Occupancy;
import com.campus.space.pojo.Reservation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/** 预约数据访问：分页/状态查询 + 冲突与配额计数（供并发创建使用）。 */
@Mapper
public interface ReservationMapper extends BaseMapper<Reservation> {

    @Select("SELECT start_at AS startAt, occupancy_end_at AS occupancyEndAt FROM reservation "
            + "WHERE room_id = #{roomId} "
            + "AND status IN ('PENDING','IN_USE','REVIEW','COMPLETED') "
            + "AND occupancy_end_at > #{rangeStart} AND start_at < #{rangeEnd}")
    List<Occupancy> selectOccupancy(@Param("roomId") Long roomId,
                                    @Param("rangeStart") LocalDateTime rangeStart,
                                    @Param("rangeEnd") LocalDateTime rangeEnd);

    @Select("SELECT COUNT(1) FROM reservation WHERE room_id = #{roomId} "
            + "AND status IN ('PENDING','IN_USE','COMPLETED','REVIEW') "
            + "AND start_at < #{endAt} AND occupancy_end_at > #{startAt}")
    long countRoomConflicts(@Param("roomId") Long roomId,
                            @Param("startAt") LocalDateTime startAt,
                            @Param("endAt") LocalDateTime endAt);

    @Select("SELECT COUNT(1) FROM reservation WHERE user_id = #{userId} "
            + "AND status IN ('PENDING','IN_USE','COMPLETED','REVIEW') "
            + "AND start_at < #{endAt} AND occupancy_end_at > #{startAt}")
    long countUserConflicts(@Param("userId") Long userId,
                            @Param("startAt") LocalDateTime startAt,
                            @Param("endAt") LocalDateTime endAt);

    @Select("SELECT COUNT(1) FROM reservation WHERE user_id = #{userId} "
            + "AND room_type_id = #{roomTypeId} "
            + "AND status IN ('PENDING','IN_USE','COMPLETED','NO_SHOW','REVIEW') "
            + "AND start_at >= #{dayStart} AND start_at < #{dayEnd}")
    long countDailyQuota(@Param("userId") Long userId,
                         @Param("roomTypeId") Long roomTypeId,
                         @Param("dayStart") LocalDateTime dayStart,
                         @Param("dayEnd") LocalDateTime dayEnd);

    @Select("SELECT * FROM reservation WHERE id = #{id} FOR UPDATE")
    Reservation selectByIdForUpdate(@Param("id") Long id);

    /** 前序预约是否仍占用房间（当前时刻占用未释放且开始时间更早）。 */
    @Select("SELECT COUNT(1) FROM reservation WHERE room_id = #{roomId} AND id <> #{excludeId} "
            + "AND status IN ('PENDING','IN_USE','COMPLETED','REVIEW') "
            + "AND occupancy_end_at > #{now} AND start_at < #{candidateStart}")
    long countPreviousOccupied(@Param("roomId") Long roomId, @Param("excludeId") Long excludeId,
                               @Param("candidateStart") LocalDateTime candidateStart,
                               @Param("now") LocalDateTime now);
}
