package com.campus.space.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import com.campus.space.common.PageData;
import com.campus.space.dto.BuildingCreateDto;
import com.campus.space.dto.ExceptionQueryDto;
import com.campus.space.dto.LockBindingDto;
import com.campus.space.dto.LockCreateDto;
import com.campus.space.dto.LockQueryDto;
import com.campus.space.dto.LockStatusDto;
import com.campus.space.dto.OpeningRulesDto;
import com.campus.space.dto.RoomCreateDto;
import com.campus.space.dto.RoomExceptionCreateDto;
import com.campus.space.dto.RoomExceptionRevokeDto;
import com.campus.space.dto.RoomQueryDto;
import com.campus.space.dto.RoomUpdateDto;
import com.campus.space.mapper.BuildingMapper;
import com.campus.space.mapper.CampusOperatingPolicyMapper;
import com.campus.space.mapper.DoorLockMapper;
import com.campus.space.mapper.LockStatusHistoryMapper;
import com.campus.space.mapper.RoomExceptionMapper;
import com.campus.space.mapper.RoomMapper;
import com.campus.space.mapper.RoomOpenRuleMapper;
import com.campus.space.mapper.RoomTypeMapper;
import com.campus.space.pojo.Building;
import com.campus.space.pojo.CampusOperatingPolicy;
import com.campus.space.pojo.DoorLock;
import com.campus.space.pojo.Room;
import com.campus.space.pojo.RoomException;
import com.campus.space.pojo.RoomOpenRule;
import com.campus.space.pojo.RoomType;
import com.campus.space.security.CurrentUser;
import com.campus.space.security.LoginUser;
import com.campus.space.service.AccessScopeService;
import com.campus.space.service.SpaceAdminService;
import com.campus.space.vo.BuildingCreatedVo;
import com.campus.space.vo.ExceptionVo;
import com.campus.space.vo.LockCreatedVo;
import com.campus.space.vo.LockVo;
import com.campus.space.vo.OpeningRulesVo;
import com.campus.space.vo.RoomSummaryVo;
import com.campus.space.vo.RuleItemVo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** 空间资源管理实现。写操作均在服务端校验角色、楼栋范围与数据约束。 */
@Service
public class SpaceAdminServiceImpl implements SpaceAdminService {

    private final BuildingMapper buildingMapper;
    private final RoomMapper roomMapper;
    private final RoomTypeMapper roomTypeMapper;
    private final DoorLockMapper doorLockMapper;
    private final RoomOpenRuleMapper openRuleMapper;
    private final RoomExceptionMapper exceptionMapper;
    private final LockStatusHistoryMapper lockStatusHistoryMapper;
    private final CampusOperatingPolicyMapper policyMapper;
    private final AccessScopeService scope;

    public SpaceAdminServiceImpl(BuildingMapper buildingMapper, RoomMapper roomMapper,
                                 RoomTypeMapper roomTypeMapper, DoorLockMapper doorLockMapper,
                                 RoomOpenRuleMapper openRuleMapper, RoomExceptionMapper exceptionMapper,
                                 LockStatusHistoryMapper lockStatusHistoryMapper,
                                 CampusOperatingPolicyMapper policyMapper, AccessScopeService scope) {
        this.buildingMapper = buildingMapper;
        this.roomMapper = roomMapper;
        this.roomTypeMapper = roomTypeMapper;
        this.doorLockMapper = doorLockMapper;
        this.openRuleMapper = openRuleMapper;
        this.exceptionMapper = exceptionMapper;
        this.lockStatusHistoryMapper = lockStatusHistoryMapper;
        this.policyMapper = policyMapper;
        this.scope = scope;
    }

    // ------------------------------------------------------------ 楼栋

    @Override
    @Transactional
    public BuildingCreatedVo createBuilding(BuildingCreateDto dto) {
        String code = dto.getBuildingCode().trim();
        if (buildingMapper.selectCount(new QueryWrapper<Building>().eq("building_code", code)) > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "楼栋编号已存在");
        }
        Building building = new Building();
        building.setBuildingCode(code);
        building.setBuildingName(dto.getBuildingName().trim());
        building.setStatus("ENABLED");
        buildingMapper.insert(building);
        return new BuildingCreatedVo(building.getId(), building.getStatus());
    }

    // ------------------------------------------------------------ 房间

    @Override
    public PageData<RoomSummaryVo> listRooms(RoomQueryDto query) {
        LoginUser current = CurrentUser.get();
        QueryWrapper<Room> wrapper = new QueryWrapper<Room>().orderByAsc("id");
        if (query.getBuildingId() != null) {
            wrapper.eq("building_id", query.getBuildingId());
        }
        if (query.getRoomType() != null && !query.getRoomType().isBlank()) {
            RoomType type = findRoomType(query.getRoomType());
            if (type == null) {
                return new PageData<>(0, List.of());
            }
            wrapper.eq("room_type_id", type.getId());
        }
        if (scope.isScoped(current)) {
            List<Long> allowed = scope.manageableBuildingIds(current);
            if (allowed.isEmpty()) {
                return new PageData<>(0, List.of());
            }
            wrapper.in("building_id", allowed);
        }
        Page<Room> page = roomMapper.selectPage(new Page<>(query.getPage(), query.getPageSize()), wrapper);
        return new PageData<>(page.getTotal(), toRoomVoList(page.getRecords()));
    }

    @Override
    public RoomSummaryVo getRoom(Long roomId) {
        return toRoomVo(requireRoom(roomId));
    }

    @Override
    @Transactional
    public RoomSummaryVo createRoom(RoomCreateDto dto) {
        LoginUser current = CurrentUser.get();
        Building building = buildingMapper.selectById(dto.getBuildingId());
        if (building == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "楼栋不存在");
        }
        scope.requireBuildingManageable(current, building.getId());
        if (!"ENABLED".equals(building.getStatus())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "楼栋已停用，不能新建房间");
        }
        RoomType type = findRoomType(dto.getRoomType());
        if (type == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "房间类型不存在: " + dto.getRoomType());
        }
        String code = dto.getRoomCode().trim();
        if (roomMapper.selectCount(new QueryWrapper<Room>()
                .eq("building_id", building.getId()).eq("room_code", code)) > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "该楼栋下房间编号已存在");
        }
        Room room = new Room();
        room.setBuildingId(building.getId());
        room.setRoomTypeId(type.getId());
        room.setRoomCode(code);
        room.setRoomName(dto.getRoomName().trim());
        room.setCapacity(dto.getCapacity());
        room.setStatus("OPEN");
        roomMapper.insert(room);
        return toRoomVo(room);
    }

    @Override
    @Transactional
    public RoomSummaryVo updateRoom(Long roomId, RoomUpdateDto dto) {
        LoginUser current = CurrentUser.get();
        Room room = requireRoom(roomId);
        scope.requireRoomManageable(current, room);
        // 关闭或维护中的房间不取消已有预约（契约要求），仅更新房间自身状态
        room.setRoomName(dto.getRoomName().trim());
        room.setCapacity(dto.getCapacity());
        room.setStatus(dto.getStatus());
        roomMapper.updateById(room);
        return toRoomVo(room);
    }

    // ------------------------------------------------------------ 门锁

    @Override
    public PageData<LockVo> listLocks(LockQueryDto query) {
        LoginUser current = CurrentUser.get();
        boolean scoped = scope.isScoped(current);
        QueryWrapper<DoorLock> wrapper = new QueryWrapper<DoorLock>().orderByAsc("id");
        Long buildingFilter = query.getBuildingId();
        if (buildingFilter != null) {
            if (scoped) {
                scope.requireBuildingManageable(current, buildingFilter);
            }
            List<Long> roomIds = roomIdsOfBuilding(buildingFilter);
            if (roomIds.isEmpty()) {
                return new PageData<>(0, List.of());
            }
            wrapper.in("room_id", roomIds);
        } else if (scoped) {
            List<Long> allowedBuildings = scope.manageableBuildingIds(current);
            List<Long> roomIds = new ArrayList<>();
            if (!allowedBuildings.isEmpty()) {
                roomIds = roomMapper.selectList(new QueryWrapper<Room>().select("id")
                        .in("building_id", allowedBuildings)).stream().map(Room::getId).toList();
            }
            if (roomIds.isEmpty()) {
                wrapper.isNull("room_id");
            } else {
                List<Long> finalRoomIds = roomIds;
                wrapper.and(w -> w.in("room_id", finalRoomIds).or().isNull("room_id"));
            }
        }
        Page<DoorLock> page = doorLockMapper.selectPage(new Page<>(query.getPage(), query.getPageSize()), wrapper);
        return new PageData<>(page.getTotal(), toLockVoList(page.getRecords()));
    }

    @Override
    @Transactional
    public LockCreatedVo createLock(LockCreateDto dto) {
        LoginUser current = CurrentUser.get();
        if (!scope.isSystemAdmin(current)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅系统管理员可新建门锁");
        }
        String code = dto.getDeviceCode().trim();
        if (doorLockMapper.selectCount(new QueryWrapper<DoorLock>().eq("device_code", code)) > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "设备编号已存在");
        }
        DoorLock lock = new DoorLock();
        lock.setDeviceCode(code);
        lock.setStatus(dto.getStatus() == null || dto.getStatus().isBlank() ? "DISABLED" : dto.getStatus());
        lock.setCredentialVersion(0);
        lock.setFailedPasswordCount(0);
        doorLockMapper.insert(lock);
        return new LockCreatedVo(lock.getId(), lock.getDeviceCode(), lock.getStatus());
    }

    @Override
    @Transactional
    public LockVo bindLock(Long lockId, LockBindingDto dto) {
        LoginUser current = CurrentUser.get();
        DoorLock lock = doorLockMapper.selectById(lockId);
        if (lock == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "门锁不存在");
        }
        boolean scoped = scope.isScoped(current);
        Room oldRoom = lock.getRoomId() == null ? null : roomMapper.selectById(lock.getRoomId());
        if (scoped && oldRoom != null) {
            // 只有原绑定房间需授权；未绑定房间的空闲门锁允许辖区管理员绑定到所属房间
            scope.requireRoomManageable(current, oldRoom);
        }
        Long newRoomId = dto.getRoomId();
        if (newRoomId != null) {
            Room newRoom = roomMapper.selectById(newRoomId);
            if (newRoom == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "房间不存在");
            }
            scope.requireRoomManageable(current, newRoom);
            DoorLock bound = doorLockMapper.selectOne(new QueryWrapper<DoorLock>().eq("room_id", newRoomId));
            if (bound != null && !bound.getId().equals(lock.getId())) {
                throw new BusinessException(ErrorCode.CONFLICT, "该房间已绑定其他门锁");
            }
        }
        doorLockMapper.update(null, new UpdateWrapper<DoorLock>()
                .eq("id", lockId).set("room_id", newRoomId));
        DoorLock updated = doorLockMapper.selectById(lockId);
        return toLockVo(updated);
    }

    @Override
    @Transactional
    public LockVo updateLockStatus(Long lockId, LockStatusDto dto) {
        LoginUser current = CurrentUser.get();
        DoorLock lock = doorLockMapper.selectById(lockId);
        if (lock == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "门锁不存在");
        }
        if (scope.isScoped(current)) {
            if (lock.getRoomId() == null) {
                throw new BusinessException(ErrorCode.FORBIDDEN, "无权管理未绑定房间的门锁");
            }
            Room room = roomMapper.selectById(lock.getRoomId());
            if (room == null) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "门锁绑定的房间不存在");
            }
            scope.requireRoomManageable(current, room);
        }
        if ("NORMAL".equals(dto.getStatus()) && lock.getRoomId() == null) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "门锁未绑定房间，不能恢复为正常状态");
        }
        if (dto.getStatus().equals(lock.getStatus())) {
            return toLockVo(lock);
        }
        lockStatusHistoryMapper.insert(lock.getId(), lock.getRoomId(), lock.getStatus(),
                dto.getStatus(), current.getUserId(), dto.getReason().trim());
        UpdateWrapper<DoorLock> update = new UpdateWrapper<DoorLock>()
                .eq("id", lock.getId()).set("status", dto.getStatus());
        if ("NORMAL".equals(dto.getStatus())) {
            update.set("failed_password_count", 0).set("locked_until", null);
        }
        doorLockMapper.update(null, update);
        return toLockVo(doorLockMapper.selectById(lock.getId()));
    }

    // ------------------------------------------------------------ 开放规则

    @Override
    public OpeningRulesVo getOpeningRules(Long roomId) {
        LoginUser current = CurrentUser.get();
        Room room = requireRoom(roomId);
        if (scope.isScoped(current)) {
            scope.requireRoomManageable(current, room);
        }
        return new OpeningRulesVo(toRuleVoList(openRuleMapper.selectList(
                new QueryWrapper<RoomOpenRule>().eq("room_id", roomId)
                        .orderByAsc("weekday", "start_time"))));
    }

    @Override
    @Transactional
    public OpeningRulesVo replaceOpeningRules(Long roomId, OpeningRulesDto dto) {
        LoginUser current = CurrentUser.get();
        Room room = requireRoom(roomId);
        if (scope.isScoped(current)) {
            scope.requireRoomManageable(current, room);
        }
        CampusOperatingPolicy policy = policyMapper.selectOne(new QueryWrapper<CampusOperatingPolicy>().eq("id", 1));
        if (policy == null || policy.getRestStart() == null || policy.getRestEnd() == null) {
            throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE, "校园休息时间规则缺失，无法校验开放规则");
        }
        List<OpeningRulesDto.RuleItem> items = dto.getRules();
        if (items.size() > 100) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则数量不能超过 100");
        }
        Set<String> seenStart = new HashSet<>();
        for (OpeningRulesDto.RuleItem item : items) {
            LocalTime start = item.getStartTime();
            LocalTime end = item.getEndTime();
            if (!end.isAfter(start)) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "规则结束时间必须晚于开始时间");
            }
            if (start.isBefore(policy.getRestEnd()) || end.isAfter(policy.getRestStart())) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                        "开放规则不得与校园休息时间（" + policy.getRestStart() + "—次日" + policy.getRestEnd() + "）重叠");
            }
            if (!seenStart.add(item.getWeekday() + "@" + start)) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                        "星期 " + item.getWeekday() + " 存在相同开始时间的重复规则");
            }
        }
        // 同星期启用规则不得重叠
        Map<Integer, List<OpeningRulesDto.RuleItem>> byWeekday = items.stream()
                .filter(item -> "ENABLED".equals(item.getStatus()))
                .collect(Collectors.groupingBy(OpeningRulesDto.RuleItem::getWeekday));
        for (Map.Entry<Integer, List<OpeningRulesDto.RuleItem>> entry : byWeekday.entrySet()) {
            List<OpeningRulesDto.RuleItem> enabled = new ArrayList<>(entry.getValue());
            enabled.sort(Comparator.comparing(OpeningRulesDto.RuleItem::getStartTime));
            for (int i = 1; i < enabled.size(); i++) {
                if (enabled.get(i).getStartTime().isBefore(enabled.get(i - 1).getEndTime())) {
                    throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                            "星期 " + entry.getKey() + " 的启用规则时间存在重叠");
                }
            }
        }
        openRuleMapper.delete(new QueryWrapper<RoomOpenRule>().eq("room_id", roomId));
        for (OpeningRulesDto.RuleItem item : items) {
            RoomOpenRule rule = new RoomOpenRule();
            rule.setRoomId(roomId);
            rule.setWeekday(item.getWeekday());
            rule.setStartTime(item.getStartTime());
            rule.setEndTime(item.getEndTime());
            rule.setStatus(item.getStatus());
            openRuleMapper.insert(rule);
        }
        return new OpeningRulesVo(toRuleVoList(openRuleMapper.selectList(
                new QueryWrapper<RoomOpenRule>().eq("room_id", roomId)
                        .orderByAsc("weekday", "start_time"))));
    }

    // ------------------------------------------------------------ 开放例外

    @Override
    public PageData<ExceptionVo> listExceptions(Long roomId, ExceptionQueryDto query) {
        LoginUser current = CurrentUser.get();
        Room room = requireRoom(roomId);
        if (scope.isScoped(current)) {
            scope.requireRoomManageable(current, room);
        }
        if (query.getFrom() != null && query.getTo() != null && query.getFrom().isAfter(query.getTo())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "查询区间无效：from 不能晚于 to");
        }
        QueryWrapper<RoomException> wrapper = new QueryWrapper<RoomException>()
                .eq("room_id", roomId).orderByDesc("start_at");
        if (query.getFrom() != null) {
            wrapper.gt("end_at", query.getFrom().atStartOfDay());
        }
        if (query.getTo() != null) {
            wrapper.lt("start_at", query.getTo().plusDays(1).atStartOfDay());
        }
        Page<RoomException> page = exceptionMapper.selectPage(
                new Page<>(query.getPage(), query.getPageSize()), wrapper);
        return new PageData<>(page.getTotal(), page.getRecords().stream().map(this::toExceptionVo).toList());
    }

    @Override
    @Transactional
    public ExceptionVo createException(Long roomId, RoomExceptionCreateDto dto) {
        LoginUser current = CurrentUser.get();
        Room room = requireRoom(roomId);
        if (scope.isScoped(current)) {
            scope.requireRoomManageable(current, room);
        }
        if (!dto.getEndAt().isAfter(dto.getStartAt())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "结束时间必须晚于开始时间");
        }
        if ("OPEN".equals(dto.getType())) {
            CampusOperatingPolicy policy = policyMapper.selectOne(
                    new QueryWrapper<CampusOperatingPolicy>().eq("id", 1));
            if (policy == null || policy.getRestStart() == null || policy.getRestEnd() == null) {
                throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE, "校园休息时间规则缺失，无法校验例外");
            }
            if (intersectsRestWindow(dto.getStartAt(), dto.getEndAt(), policy)) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                        "开放例外不得绕开校园休息时间（" + policy.getRestStart() + "—次日" + policy.getRestEnd() + "）");
            }
        }
        RoomException exception = new RoomException();
        exception.setRoomId(roomId);
        exception.setStartAt(dto.getStartAt());
        exception.setEndAt(dto.getEndAt());
        exception.setExceptionType(dto.getType());
        exception.setReason(dto.getReason().trim());
        exception.setCreatedBy(current.getUserId());
        exception.setStatus("ACTIVE");
        exceptionMapper.insert(exception);
        return toExceptionVo(exceptionMapper.selectById(exception.getId()));
    }

    @Override
    @Transactional
    public ExceptionVo revokeException(Long exceptionId, RoomExceptionRevokeDto dto) {
        LoginUser current = CurrentUser.get();
        RoomException exception = exceptionMapper.selectById(exceptionId);
        if (exception == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "房间例外不存在");
        }
        Room room = requireRoom(exception.getRoomId());
        if (scope.isScoped(current)) {
            scope.requireRoomManageable(current, room);
        }
        if (!"ACTIVE".equals(exception.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "该例外已撤销");
        }
        exceptionMapper.update(null, new UpdateWrapper<RoomException>()
                .eq("id", exceptionId).eq("status", "ACTIVE")
                .set("status", "REVOKED")
                .set("revoked_at", LocalDateTime.now())
                .set("revoked_by", current.getUserId())
                .set("revoke_reason", dto.getReason().trim()));
        return toExceptionVo(exceptionMapper.selectById(exceptionId));
    }

    // ------------------------------------------------------------ 内部工具

    private RoomType findRoomType(String code) {
        return roomTypeMapper.selectOne(new QueryWrapper<RoomType>().eq("type_code", code));
    }

    private Room requireRoom(Long roomId) {
        Room room = roomMapper.selectById(roomId);
        if (room == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "房间不存在");
        }
        return room;
    }

    private List<Long> roomIdsOfBuilding(Long buildingId) {
        return roomMapper.selectList(new QueryWrapper<Room>().select("id").eq("building_id", buildingId))
                .stream().map(Room::getId).toList();
    }

    private RoomSummaryVo toRoomVo(Room room) {
        return toRoomVoList(List.of(room)).get(0);
    }

    private List<RoomSummaryVo> toRoomVoList(List<Room> rooms) {
        if (rooms.isEmpty()) {
            return List.of();
        }
        Set<Long> buildingIds = rooms.stream().map(Room::getBuildingId).collect(Collectors.toSet());
        Set<Long> typeIds = rooms.stream().map(Room::getRoomTypeId).collect(Collectors.toSet());
        Map<Long, String> buildingNames = buildingMapper.selectBatchIds(buildingIds).stream()
                .collect(Collectors.toMap(Building::getId, Building::getBuildingName, (a, b) -> a));
        Map<Long, String> typeCodes = roomTypeMapper.selectBatchIds(typeIds).stream()
                .collect(Collectors.toMap(RoomType::getId, RoomType::getTypeCode, (a, b) -> a));
        List<RoomSummaryVo> result = new ArrayList<>(rooms.size());
        for (Room room : rooms) {
            RoomSummaryVo vo = new RoomSummaryVo();
            vo.setId(room.getId());
            vo.setBuildingId(room.getBuildingId());
            vo.setBuildingName(buildingNames.get(room.getBuildingId()));
            vo.setRoomType(typeCodes.get(room.getRoomTypeId()));
            vo.setRoomCode(room.getRoomCode());
            vo.setRoomName(room.getRoomName());
            vo.setCapacity(room.getCapacity());
            vo.setStatus(room.getStatus());
            result.add(vo);
        }
        return result;
    }

    private LockVo toLockVo(DoorLock lock) {
        return toLockVoList(List.of(lock)).get(0);
    }

    private List<LockVo> toLockVoList(List<DoorLock> locks) {
        if (locks.isEmpty()) {
            return List.of();
        }
        Set<Long> roomIds = locks.stream().map(DoorLock::getRoomId).filter(java.util.Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> roomNames = new HashMap<>();
        if (!roomIds.isEmpty()) {
            roomNames = roomMapper.selectBatchIds(roomIds).stream()
                    .collect(Collectors.toMap(Room::getId, Room::getRoomName, (a, b) -> a));
        }
        List<LockVo> result = new ArrayList<>(locks.size());
        for (DoorLock lock : locks) {
            LockVo vo = new LockVo();
            vo.setId(lock.getId());
            vo.setDeviceCode(lock.getDeviceCode());
            vo.setRoomId(lock.getRoomId());
            vo.setRoomName(lock.getRoomId() == null ? null : roomNames.get(lock.getRoomId()));
            vo.setStatus(lock.getStatus());
            vo.setLockedUntil(lock.getLockedUntil());
            result.add(vo);
        }
        return result;
    }

    private RuleItemVo toRuleVo(RoomOpenRule rule) {
        RuleItemVo vo = new RuleItemVo();
        vo.setId(rule.getId());
        vo.setWeekday(rule.getWeekday());
        vo.setStartTime(rule.getStartTime());
        vo.setEndTime(rule.getEndTime());
        vo.setStatus(rule.getStatus());
        return vo;
    }

    private List<RuleItemVo> toRuleVoList(List<RoomOpenRule> rules) {
        return rules.stream().map(this::toRuleVo).toList();
    }

    private ExceptionVo toExceptionVo(RoomException exception) {
        ExceptionVo vo = new ExceptionVo();
        vo.setId(exception.getId());
        vo.setStartAt(exception.getStartAt());
        vo.setEndAt(exception.getEndAt());
        vo.setType(exception.getExceptionType());
        vo.setStatus(exception.getStatus());
        vo.setReason(exception.getReason());
        vo.setCreatedAt(exception.getCreatedAt());
        vo.setRevokedAt(exception.getRevokedAt());
        vo.setRevokeReason(exception.getRevokeReason());
        return vo;
    }

    /** 例外区间是否与任一自然日的休息窗口相交（休息窗口为 [当日 restStart, 次日 restEnd)）。 */
    private boolean intersectsRestWindow(LocalDateTime start, LocalDateTime end,
                                         CampusOperatingPolicy policy) {
        LocalDate day = start.toLocalDate().minusDays(1);
        LocalDate lastDay = end.toLocalDate();
        while (!day.isAfter(lastDay)) {
            LocalDateTime restStart = day.atTime(policy.getRestStart());
            LocalDateTime restEnd = day.plusDays(1).atTime(policy.getRestEnd());
            if (start.isBefore(restEnd) && end.isAfter(restStart)) {
                return true;
            }
            day = day.plusDays(1);
        }
        return false;
    }
}
