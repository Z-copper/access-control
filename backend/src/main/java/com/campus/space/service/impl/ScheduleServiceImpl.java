package com.campus.space.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import com.campus.space.mapper.BuildingMapper;
import com.campus.space.mapper.CampusOperatingPolicyMapper;
import com.campus.space.mapper.DoorLockMapper;
import com.campus.space.mapper.ReservationMapper;
import com.campus.space.mapper.RoomExceptionMapper;
import com.campus.space.mapper.RoomMapper;
import com.campus.space.mapper.RoomOpenRuleMapper;
import com.campus.space.mapper.RoomTypeMapper;
import com.campus.space.pojo.Building;
import com.campus.space.pojo.CampusOperatingPolicy;
import com.campus.space.pojo.DoorLock;
import com.campus.space.pojo.Occupancy;
import com.campus.space.pojo.Room;
import com.campus.space.pojo.RoomException;
import com.campus.space.pojo.RoomOpenRule;
import com.campus.space.pojo.RoomType;
import com.campus.space.service.ScheduleService;
import com.campus.space.vo.ScheduleVo;
import com.campus.space.vo.SlotVo;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 时段看板实现。只读，不修改任何数据。
 * 规则覆盖判定：某时段必须被单条启用规则或单条生效 OPEN 例外完整覆盖才算开放；
 * CLOSED 例外只要与该时段有交集即关闭该时段。
 */
@Service
public class ScheduleServiceImpl implements ScheduleService {

    private static final int DEFAULT_SLOT_MINUTES = 30;

    private final RoomMapper roomMapper;
    private final RoomTypeMapper roomTypeMapper;
    private final BuildingMapper buildingMapper;
    private final DoorLockMapper doorLockMapper;
    private final RoomOpenRuleMapper openRuleMapper;
    private final RoomExceptionMapper exceptionMapper;
    private final CampusOperatingPolicyMapper policyMapper;
    private final ReservationMapper reservationMapper;

    public ScheduleServiceImpl(RoomMapper roomMapper, RoomTypeMapper roomTypeMapper,
                               BuildingMapper buildingMapper, DoorLockMapper doorLockMapper,
                               RoomOpenRuleMapper openRuleMapper, RoomExceptionMapper exceptionMapper,
                               CampusOperatingPolicyMapper policyMapper, ReservationMapper reservationMapper) {
        this.roomMapper = roomMapper;
        this.roomTypeMapper = roomTypeMapper;
        this.buildingMapper = buildingMapper;
        this.doorLockMapper = doorLockMapper;
        this.openRuleMapper = openRuleMapper;
        this.exceptionMapper = exceptionMapper;
        this.policyMapper = policyMapper;
        this.reservationMapper = reservationMapper;
    }

    @Override
    public ScheduleVo getSchedule(Long roomId, LocalDate date) {
        Room room = roomMapper.selectById(roomId);
        if (room == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "房间不存在");
        }
        if (date == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "date 不能为空");
        }
        RoomType type = roomTypeMapper.selectById(room.getRoomTypeId());
        int slotMinutes = type != null && type.getSlotMinutes() != null && type.getSlotMinutes() > 0
                ? type.getSlotMinutes() : DEFAULT_SLOT_MINUTES;
        CampusOperatingPolicy policy = policyMapper.selectOne(
                new QueryWrapper<CampusOperatingPolicy>().eq("id", 1));
        if (policy == null || policy.getRestStart() == null || policy.getRestEnd() == null) {
            throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE, "校园休息时间规则缺失，无法生成时段");
        }
        LocalDateTime windowStart = date.atTime(policy.getRestEnd());
        LocalDateTime windowEnd = date.atTime(policy.getRestStart());
        Building building = buildingMapper.selectById(room.getBuildingId());
        DoorLock lock = doorLockMapper.selectOne(new QueryWrapper<DoorLock>().eq("room_id", roomId));
        int weekday = date.getDayOfWeek().getValue();
        List<RoomOpenRule> rules = openRuleMapper.selectList(new QueryWrapper<RoomOpenRule>()
                .eq("room_id", roomId).eq("weekday", weekday).eq("status", "ENABLED"));
        List<RoomException> exceptions = exceptionMapper.selectList(new QueryWrapper<RoomException>()
                .eq("room_id", roomId).eq("status", "ACTIVE")
                .lt("start_at", windowEnd).gt("end_at", windowStart));
        List<Occupancy> occupancies = reservationMapper.selectOccupancy(roomId, windowStart, windowEnd);
        LocalDateTime now = LocalDateTime.now();

        List<SlotVo> slots = new ArrayList<>();
        LocalDateTime slotCursor = windowStart;
        while (slotCursor.isBefore(windowEnd)) {
            final LocalDateTime slotStart = slotCursor;
            final LocalDateTime slotEnd = slotStart.plusMinutes(slotMinutes);
            if (slotEnd.isAfter(windowEnd)) {
                break;
            }
            String reason = null;
            if (slotStart.isBefore(now)) {
                reason = "PAST";
            } else if (building == null || !"ENABLED".equals(building.getStatus())) {
                reason = "BUILDING_DISABLED";
            } else if (!"OPEN".equals(room.getStatus())) {
                reason = "ROOM_UNAVAILABLE";
            } else if (lock == null || !"NORMAL".equals(lock.getStatus())) {
                reason = "LOCK_UNAVAILABLE";
            } else {
                boolean closed = exceptions.stream().anyMatch(item -> "CLOSED".equals(item.getExceptionType())
                        && item.getStartAt().isBefore(slotEnd) && item.getEndAt().isAfter(slotStart));
                if (closed) {
                    reason = "EXCEPTION_CLOSED";
                } else {
                    boolean ruleCovers = rules.stream().anyMatch(rule ->
                            !rule.getStartTime().isAfter(slotStart.toLocalTime())
                                    && !rule.getEndTime().isBefore(slotEnd.toLocalTime()));
                    boolean openCovers = exceptions.stream().anyMatch(item -> "OPEN".equals(item.getExceptionType())
                            && !item.getStartAt().isAfter(slotStart) && !item.getEndAt().isBefore(slotEnd));
                    boolean occupied = occupancies.stream().anyMatch(item ->
                            item.getStartAt().isBefore(slotEnd) && item.getOccupancyEndAt().isAfter(slotStart));
                    if (!ruleCovers && !openCovers) {
                        reason = "NO_OPEN_HOURS";
                    } else if (occupied) {
                        reason = "OCCUPIED";
                    }
                }
            }
            slots.add(new SlotVo(slotStart, slotEnd, reason == null, reason));
            slotCursor = slotCursor.plusMinutes(slotMinutes);
        }
        ScheduleVo vo = new ScheduleVo();
        vo.setDate(date);
        vo.setSlots(slots);
        return vo;
    }
}
