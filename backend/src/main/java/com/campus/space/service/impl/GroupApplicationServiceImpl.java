package com.campus.space.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import com.campus.space.common.PageData;
import com.campus.space.config.CampusProperties;
import com.campus.space.dto.GroupApplicationCreateDto;
import com.campus.space.dto.GroupApplicationQueryDto;
import com.campus.space.dto.GroupCancelDto;
import com.campus.space.dto.GroupReviewDto;
import com.campus.space.mapper.AccessRequestMapper;
import com.campus.space.mapper.AdminBuildingMapper;
import com.campus.space.mapper.BuildingMapper;
import com.campus.space.mapper.CampusOperatingPolicyMapper;
import com.campus.space.mapper.DoorLockMapper;
import com.campus.space.mapper.GroupApplicationMapper;
import com.campus.space.mapper.ReservationMapper;
import com.campus.space.mapper.RoomExceptionMapper;
import com.campus.space.mapper.RoomMapper;
import com.campus.space.mapper.RoomOpenRuleMapper;
import com.campus.space.mapper.RoomTypeMapper;
import com.campus.space.mapper.SysUserMapper;
import com.campus.space.pojo.AccessRequest;
import com.campus.space.pojo.ApiIdempotency;
import com.campus.space.pojo.Building;
import com.campus.space.pojo.CampusOperatingPolicy;
import com.campus.space.pojo.DoorLock;
import com.campus.space.pojo.GroupApplication;
import com.campus.space.pojo.Reservation;
import com.campus.space.pojo.Room;
import com.campus.space.pojo.RoomException;
import com.campus.space.pojo.RoomOpenRule;
import com.campus.space.pojo.RoomType;
import com.campus.space.pojo.SysUser;
import com.campus.space.security.CurrentUser;
import com.campus.space.security.LoginUser;
import com.campus.space.service.AccessScopeService;
import com.campus.space.service.GroupApplicationService;
import com.campus.space.service.IdempotencyService;
import com.campus.space.vo.GroupApplicationVo;
import com.campus.space.vo.GroupCancelVo;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 活动室团体申请：待审核不占房；审核通过时加锁复验时间、容量、资源、冲突并生成预约；
 * 驳回/撤回/取消释放当日次数；取消已通过的申请按活动室取消截止联动预约。
 */
@Service
public class GroupApplicationServiceImpl implements GroupApplicationService {

    private static final Logger log = LoggerFactory.getLogger(GroupApplicationServiceImpl.class);

    private final GroupApplicationMapper groupApplicationMapper;
    private final RoomMapper roomMapper;
    private final RoomTypeMapper roomTypeMapper;
    private final BuildingMapper buildingMapper;
    private final DoorLockMapper doorLockMapper;
    private final RoomOpenRuleMapper openRuleMapper;
    private final RoomExceptionMapper exceptionMapper;
    private final CampusOperatingPolicyMapper policyMapper;
    private final ReservationMapper reservationMapper;
    private final SysUserMapper userMapper;
    private final AdminBuildingMapper adminBuildingMapper;
    private final AccessRequestMapper accessRequestMapper;
    private final IdempotencyService idempotencyService;
    private final AccessScopeService scope;
    private final CampusProperties properties;
    private final ObjectMapper objectMapper;

    public GroupApplicationServiceImpl(GroupApplicationMapper groupApplicationMapper, RoomMapper roomMapper,
                                       RoomTypeMapper roomTypeMapper, BuildingMapper buildingMapper,
                                       DoorLockMapper doorLockMapper, RoomOpenRuleMapper openRuleMapper,
                                       RoomExceptionMapper exceptionMapper, CampusOperatingPolicyMapper policyMapper,
                                       ReservationMapper reservationMapper, SysUserMapper userMapper,
                                       AdminBuildingMapper adminBuildingMapper, AccessRequestMapper accessRequestMapper,
                                       IdempotencyService idempotencyService, AccessScopeService scope,
                                       CampusProperties properties, ObjectMapper objectMapper) {
        this.groupApplicationMapper = groupApplicationMapper;
        this.roomMapper = roomMapper;
        this.roomTypeMapper = roomTypeMapper;
        this.buildingMapper = buildingMapper;
        this.doorLockMapper = doorLockMapper;
        this.openRuleMapper = openRuleMapper;
        this.exceptionMapper = exceptionMapper;
        this.policyMapper = policyMapper;
        this.reservationMapper = reservationMapper;
        this.userMapper = userMapper;
        this.adminBuildingMapper = adminBuildingMapper;
        this.accessRequestMapper = accessRequestMapper;
        this.idempotencyService = idempotencyService;
        this.scope = scope;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    private record Validated(Room room, RoomType type, CampusOperatingPolicy policy) {
    }

    // ------------------------------------------------------------ 创建

    @Override
    @Transactional
    public GroupApplicationVo create(GroupApplicationCreateDto dto, String idempotencyKey) {
        LoginUser current = CurrentUser.get();
        ApiIdempotency existing = idempotencyService.begin("group.application.create", idempotencyKey, dto);
        if (existing != null) {
            return replayVo(existing, current);
        }
        Validated validated = validate(dto, current.getUserId(), null);
        GroupApplication application = new GroupApplication();
        application.setApplicantId(current.getUserId());
        application.setRoomId(validated.room().getId());
        application.setGroupName(dto.getGroupName().trim());
        application.setEventName(dto.getEventName().trim());
        application.setExpectedPeople(dto.getExpectedPeople());
        application.setStartAt(dto.getStartAt());
        application.setEndAt(dto.getEndAt());
        application.setStatus("PENDING");
        groupApplicationMapper.insert(application);
        idempotencyService.complete(current, "group.application.create", idempotencyKey,
                "GROUP_APPLICATION", String.valueOf(application.getId()));
        log.info("创建活动室申请: id={}, roomId={}, applicant={}, startAt={}, endAt={}",
                application.getId(), application.getRoomId(), current.getUserId(),
                application.getStartAt(), application.getEndAt());
        return toVoList(List.of(application)).get(0);
    }

    // ------------------------------------------------------------ 审核前修改

    @Override
    @Transactional
    public GroupApplicationVo update(Long id, GroupApplicationCreateDto dto, String idempotencyKey) {
        LoginUser current = CurrentUser.get();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", id);
        payload.put("body", dto);
        ApiIdempotency existing = idempotencyService.begin("group.application.update", idempotencyKey, payload);
        if (existing != null) {
            return replayVo(existing, current);
        }
        GroupApplication application = requireOwned(id, current);
        if (!"PENDING".equals(application.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "仅待审核的申请可以修改");
        }
        Validated validated = validate(dto, current.getUserId(), id);
        GroupApplication locked = groupApplicationMapper.selectByIdForUpdate(id);
        if (locked == null || !locked.getApplicantId().equals(current.getUserId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "申请不存在");
        }
        if (!"PENDING".equals(locked.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "仅待审核的申请可以修改");
        }
        groupApplicationMapper.update(null, new UpdateWrapper<GroupApplication>()
                .eq("id", id).eq("status", "PENDING")
                .set("room_id", validated.room().getId())
                .set("group_name", dto.getGroupName().trim())
                .set("event_name", dto.getEventName().trim())
                .set("expected_people", dto.getExpectedPeople())
                .set("start_at", dto.getStartAt())
                .set("end_at", dto.getEndAt()));
        GroupApplication refreshed = groupApplicationMapper.selectById(id);
        idempotencyService.complete(current, "group.application.update", idempotencyKey,
                "GROUP_APPLICATION", String.valueOf(id));
        return toVoList(List.of(refreshed)).get(0);
    }

    // ------------------------------------------------------------ 查询

    @Override
    public PageData<GroupApplicationVo> list(GroupApplicationQueryDto query) {
        LoginUser current = CurrentUser.get();
        QueryWrapper<GroupApplication> wrapper = new QueryWrapper<>();
        if (!current.hasRole("SYSTEM_ADMIN")) {
            if (current.hasRole("ROOM_ADMIN")) {
                List<Long> buildings = adminBuildingMapper.selectBuildingIds(current.getUserId());
                if (buildings.isEmpty()) {
                    return new PageData<>(0, List.of());
                }
                List<Long> roomIds = roomMapper.selectList(new QueryWrapper<Room>().select("id")
                                .in("building_id", buildings)).stream().map(Room::getId).toList();
                if (roomIds.isEmpty()) {
                    return new PageData<>(0, List.of());
                }
                wrapper.in("room_id", roomIds);
            } else {
                wrapper.eq("applicant_id", current.getUserId());
            }
        }
        if (query.getStatus() != null && !query.getStatus().isBlank()) {
            wrapper.eq("status", query.getStatus());
        }
        wrapper.orderByDesc("created_at").orderByDesc("id");
        Page<GroupApplication> page = groupApplicationMapper.selectPage(
                new Page<>(query.getPage(), query.getPageSize()), wrapper);
        return new PageData<>(page.getTotal(), toVoList(page.getRecords()));
    }

    // ------------------------------------------------------------ 审核

    @Override
    @Transactional
    public GroupApplicationVo review(Long id, GroupReviewDto dto, String idempotencyKey) {
        LoginUser current = CurrentUser.get();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", id);
        payload.put("body", dto);
        ApiIdempotency existing = idempotencyService.begin("group.application.review", idempotencyKey, payload);
        if (existing != null) {
            return replayVo(existing, current);
        }
        GroupApplication application = groupApplicationMapper.selectById(id);
        if (application == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "申请不存在");
        }
        Room room = roomMapper.selectById(application.getRoomId());
        if (room == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "申请的房间不存在");
        }
        scope.requireRoomManageable(current, room);
        if (!"PENDING".equals(application.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "当前状态的申请不可审核");
        }
        LocalDateTime now = LocalDateTime.now();
        if ("REJECT".equals(dto.getDecision())) {
            if (dto.getComment() == null || dto.getComment().isBlank()) {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR, "驳回必须填写原因");
            }
            GroupApplication locked = groupApplicationMapper.selectByIdForUpdate(id);
            if (locked == null || !"PENDING".equals(locked.getStatus())) {
                throw new BusinessException(ErrorCode.CONFLICT, "申请状态已变化，请刷新后重试");
            }
            groupApplicationMapper.update(null, new UpdateWrapper<GroupApplication>()
                    .eq("id", id).eq("status", "PENDING")
                    .set("status", "REJECTED")
                    .set("reviewer_id", current.getUserId())
                    .set("review_comment", dto.getComment().trim())
                    .set("reviewed_at", now));
            idempotencyService.complete(current, "group.application.review", idempotencyKey,
                    "GROUP_APPLICATION", String.valueOf(id));
            return toVoList(List.of(groupApplicationMapper.selectById(id))).get(0);
        }
        if (!"APPROVE".equals(dto.getDecision())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "decision 只能为 APPROVE 或 REJECT");
        }
        GroupApplicationCreateDto check = new GroupApplicationCreateDto();
        check.setRoomId(application.getRoomId());
        check.setGroupName(application.getGroupName());
        check.setEventName(application.getEventName());
        check.setExpectedPeople(application.getExpectedPeople());
        check.setStartAt(application.getStartAt());
        check.setEndAt(application.getEndAt());
        // 加锁顺序：房间 → 用户 → 申请
        Validated validated = validate(check, application.getApplicantId(), id);
        GroupApplication locked = groupApplicationMapper.selectByIdForUpdate(id);
        if (locked == null || !"PENDING".equals(locked.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "申请状态已变化，请刷新后重试");
        }
        Reservation reservation = buildReservation(locked, validated);
        try {
            reservationMapper.insert(reservation);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(ErrorCode.CONFLICT, "该申请已生成预约");
        }
        groupApplicationMapper.update(null, new UpdateWrapper<GroupApplication>()
                .eq("id", id).eq("status", "PENDING")
                .set("status", "APPROVED")
                .set("reviewer_id", current.getUserId())
                .set("review_comment", dto.getComment() == null || dto.getComment().isBlank()
                        ? null : dto.getComment().trim())
                .set("reviewed_at", now));
        idempotencyService.complete(current, "group.application.review", idempotencyKey,
                "GROUP_APPLICATION", String.valueOf(id));
        log.info("审核通过活动室申请: id={}, reservationId={}, reviewer={}",
                id, reservation.getId(), current.getUserId());
        return toVoList(List.of(groupApplicationMapper.selectById(id))).get(0);
    }

    // ------------------------------------------------------------ 撤回 / 取消

    @Override
    @Transactional
    public GroupCancelVo cancel(Long id, GroupCancelDto dto, String idempotencyKey) {
        LoginUser current = CurrentUser.get();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", id);
        payload.put("body", dto);
        ApiIdempotency existing = idempotencyService.begin("group.application.cancel", idempotencyKey, payload);
        if (existing != null) {
            return replayCancel(existing, current);
        }
        GroupApplication application = requireOwned(id, current);
        LocalDateTime now = LocalDateTime.now();
        if ("PENDING".equals(application.getStatus())) {
            int updated = groupApplicationMapper.update(null, new UpdateWrapper<GroupApplication>()
                    .eq("id", id).eq("status", "PENDING")
                    .set("status", "WITHDRAWN")
                    .set("withdrawn_at", now)
                    .set("withdrawn_by", current.getUserId()));
            if (updated == 0) {
                throw new BusinessException(ErrorCode.CONFLICT, "申请状态已变化，请刷新后重试");
            }
            idempotencyService.complete(current, "group.application.cancel", idempotencyKey,
                    "GROUP_APPLICATION", String.valueOf(id));
            return new GroupCancelVo(id, "WITHDRAWN");
        }
        if ("WITHDRAWN".equals(application.getStatus()) || "CANCELLED".equals(application.getStatus())) {
            idempotencyService.complete(current, "group.application.cancel", idempotencyKey,
                    "GROUP_APPLICATION", String.valueOf(id));
            return new GroupCancelVo(id, application.getStatus());
        }
        if (!"APPROVED".equals(application.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "当前状态的申请不可撤回或取消");
        }
        Room room = roomMapper.selectById(application.getRoomId());
        if (room == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "申请的房间不存在");
        }
        roomMapper.selectByIdForUpdate(room.getId());
        userMapper.selectByIdForUpdate(application.getApplicantId());
        GroupApplication locked = groupApplicationMapper.selectByIdForUpdate(id);
        if (locked == null || !locked.getApplicantId().equals(current.getUserId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "申请不存在");
        }
        if (!"APPROVED".equals(locked.getStatus())) {
            if ("WITHDRAWN".equals(locked.getStatus()) || "CANCELLED".equals(locked.getStatus())) {
                idempotencyService.complete(current, "group.application.cancel", idempotencyKey,
                        "GROUP_APPLICATION", String.valueOf(id));
                return new GroupCancelVo(id, locked.getStatus());
            }
            throw new BusinessException(ErrorCode.CONFLICT, "当前状态的申请不可撤回或取消");
        }
        Reservation linked = reservationMapper.selectOne(new QueryWrapper<Reservation>()
                .eq("group_application_id", id));
        if (linked == null) {
            throw new BusinessException(ErrorCode.CONFLICT, "申请关联的预约不存在");
        }
        Reservation reservation = reservationMapper.selectByIdForUpdate(linked.getId());
        if (reservation == null || !"PENDING".equals(reservation.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "关联预约当前状态不可取消");
        }
        if (now.isAfter(reservation.getCancelDeadlineAt())) {
            throw new BusinessException(ErrorCode.DEADLINE_PASSED,
                    "已超过活动室取消截止时间，请联系房间管理员处理");
        }
        String reason = dto == null || dto.getReason() == null || dto.getReason().isBlank()
                ? "本人取消团体活动" : dto.getReason().trim();
        reservationMapper.update(null, new UpdateWrapper<Reservation>()
                .eq("id", reservation.getId()).eq("status", "PENDING")
                .set("status", "CANCELLED")
                .set("cancelled_at", now)
                .set("cancelled_by", current.getUserId())
                .set("cancellation_reason", reason)
                .setSql("password_version = password_version + 1"));
        accessRequestMapper.update(null, new UpdateWrapper<AccessRequest>()
                .eq("reservation_id", reservation.getId()).eq("status", "PENDING")
                .set("status", "REVOKED").set("completed_at", now));
        groupApplicationMapper.update(null, new UpdateWrapper<GroupApplication>()
                .eq("id", id).eq("status", "APPROVED")
                .set("status", "CANCELLED")
                .set("cancelled_at", now)
                .set("cancelled_by", current.getUserId()));
        idempotencyService.complete(current, "group.application.cancel", idempotencyKey,
                "GROUP_APPLICATION", String.valueOf(id));
        log.info("取消已通过的活动室申请: id={}, reservationId={}", id, reservation.getId());
        return new GroupCancelVo(id, "CANCELLED");
    }

    // ------------------------------------------------------------ 校验与映射

    private Validated validate(GroupApplicationCreateDto dto, Long applicantId, Long excludeId) {
        LocalDateTime start = dto.getStartAt();
        LocalDateTime end = dto.getEndAt();
        LocalDateTime now = LocalDateTime.now();
        if (!end.isAfter(start)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "结束时间必须晚于开始时间");
        }
        Room room = roomMapper.selectById(dto.getRoomId());
        if (room == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "房间不存在");
        }
        RoomType type = roomTypeMapper.selectById(room.getRoomTypeId());
        if (type == null) {
            throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE, "房间类型配置缺失");
        }
        if (!"ACTIVITY".equals(type.getTypeCode())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "团体申请仅支持活动室");
        }
        int slotMinutes = type.getSlotMinutes() == null ? 30 : type.getSlotMinutes();
        int maxDuration = type.getMaxDurationMinutes() == null ? 240 : type.getMaxDurationMinutes();
        int maxAdvance = type.getMaxAdvanceDays() == null ? 3 : type.getMaxAdvanceDays();
        if (start.isBefore(now)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "开始时间不得早于当前时间");
        }
        if (!aligned(start, slotMinutes) || !aligned(end, slotMinutes)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "起止时间须按 " + slotMinutes + " 分钟粒度对齐");
        }
        long minutes = Duration.between(start, end).toMinutes();
        if (minutes > maxDuration) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "单次活动时长不能超过 " + maxDuration + " 分钟");
        }
        LocalDate today = LocalDate.now();
        LocalDate startDate = start.toLocalDate();
        if (startDate.isBefore(today) || startDate.isAfter(today.plusDays(maxAdvance))) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "活动室只能预约今天及之后 " + maxAdvance + " 天内的时段");
        }
        if (dto.getExpectedPeople() == null || dto.getExpectedPeople() < 1) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "人数至少为 1");
        }
        if (room.getCapacity() != null && dto.getExpectedPeople() > room.getCapacity()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "人数不能超过房间容量（" + room.getCapacity() + " 人）");
        }
        // 加锁顺序：房间 → 用户
        Room lockedRoom = roomMapper.selectByIdForUpdate(room.getId());
        if (lockedRoom == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "房间不存在");
        }
        SysUser lockedUser = userMapper.selectByIdForUpdate(applicantId);
        if (lockedUser == null || !"ENABLED".equals(lockedUser.getStatus())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "账号不可用");
        }
        if (lockedRoom.getCapacity() != null && dto.getExpectedPeople() > lockedRoom.getCapacity()) {
            throw new BusinessException(ErrorCode.CONFLICT,
                    "人数超过房间当前容量（" + lockedRoom.getCapacity() + " 人）");
        }
        Building building = buildingMapper.selectById(lockedRoom.getBuildingId());
        if (building == null || !"ENABLED".equals(building.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "楼栋已停用，暂不可申请");
        }
        if (!"OPEN".equals(lockedRoom.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "房间当前不可申请");
        }
        DoorLock lock = doorLockMapper.selectOne(new QueryWrapper<DoorLock>().eq("room_id", lockedRoom.getId()));
        if (lock == null || !"NORMAL".equals(lock.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "门锁异常或停用，暂停新申请，请联系管理员");
        }
        CampusOperatingPolicy policy = policyMapper.selectOne(
                new QueryWrapper<CampusOperatingPolicy>().eq("id", 1));
        if (policy == null || policy.getRestStart() == null || policy.getRestEnd() == null) {
            throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE, "校园休息时间规则缺失，无法校验申请");
        }
        if (intersectsRestWindow(start, end, policy)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "活动时段不得与校园休息时间（" + policy.getRestStart() + "—次日" + policy.getRestEnd() + "）重叠");
        }
        int weekday = startDate.getDayOfWeek().getValue();
        List<RoomOpenRule> rules = openRuleMapper.selectList(new QueryWrapper<RoomOpenRule>()
                .eq("room_id", lockedRoom.getId()).eq("weekday", weekday).eq("status", "ENABLED"));
        List<RoomException> exceptions = exceptionMapper.selectList(new QueryWrapper<RoomException>()
                .eq("room_id", lockedRoom.getId()).eq("status", "ACTIVE")
                .lt("start_at", end).gt("end_at", start));
        if (exceptions.stream().anyMatch(item -> "CLOSED".equals(item.getExceptionType())
                && item.getStartAt().isBefore(end) && item.getEndAt().isAfter(start))) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "所选时段已被临时关闭");
        }
        boolean ruleCovers = rules.stream().anyMatch(rule ->
                !rule.getStartTime().isAfter(start.toLocalTime()) && !rule.getEndTime().isBefore(end.toLocalTime()));
        boolean openCovers = exceptions.stream().anyMatch(item -> "OPEN".equals(item.getExceptionType())
                && !item.getStartAt().isAfter(start) && !item.getEndAt().isBefore(end));
        if (!ruleCovers && !openCovers) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "所选时段不在房间开放时间内");
        }
        if (groupApplicationMapper.countUserOverlap(applicantId, start, end, excludeId) > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "与本人其他活动室申请时间冲突");
        }
        if (reservationMapper.countUserConflicts(applicantId, start, end) > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "与本人其他预约时间冲突");
        }
        if (reservationMapper.countRoomConflicts(lockedRoom.getId(), start, end) > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "所选时段已被预约");
        }
        if (type.getDailyLimit() != null) {
            long used = groupApplicationMapper.countDailyUsage(applicantId, type.getId(),
                    startDate.atStartOfDay(), startDate.plusDays(1).atStartOfDay(), excludeId);
            if (used >= type.getDailyLimit()) {
                throw new BusinessException(ErrorCode.CONFLICT,
                        "已达当日活动室申请上限（" + type.getDailyLimit() + " 次）");
            }
        }
        return new Validated(lockedRoom, type, policy);
    }

    private Reservation buildReservation(GroupApplication application, Validated validated) {
        RoomType type = validated.type();
        Reservation reservation = new Reservation();
        reservation.setReservationCode(nextReservationCode());
        reservation.setUserId(application.getApplicantId());
        reservation.setRoomId(validated.room().getId());
        reservation.setRoomTypeId(type.getId());
        reservation.setGroupApplicationId(application.getId());
        reservation.setStartAt(application.getStartAt());
        reservation.setPlannedEndAt(application.getEndAt());
        reservation.setOccupancyEndAt(application.getEndAt());
        reservation.setPasswordVersion(0);
        reservation.setPasswordKeyId(properties.getPassword().getKeyId());
        reservation.setCancelDeadlineAt(application.getStartAt().minusMinutes(type.getCancelBeforeMinutes()));
        reservation.setPasswordValidFrom(application.getStartAt().minusMinutes(type.getPasswordEarlyMinutes()));
        reservation.setCheckinDeadlineAt(application.getStartAt().plusMinutes(type.getCheckinDeadlineMinutes()));
        reservation.setReceiptTtlSeconds(type.getReceiptTtlSeconds());
        reservation.setSlotMinutes(type.getSlotMinutes());
        reservation.setRulesSnapshot(buildRulesSnapshot(type, validated.policy()));
        reservation.setStatus("PENDING");
        return reservation;
    }

    private GroupApplication requireOwned(Long id, LoginUser current) {
        GroupApplication application = groupApplicationMapper.selectById(id);
        if (application == null || !application.getApplicantId().equals(current.getUserId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "申请不存在");
        }
        return application;
    }

    private GroupApplicationVo replayVo(ApiIdempotency existing, LoginUser current) {
        if (!"GROUP_APPLICATION".equals(existing.getResultType()) || existing.getResultId() == null) {
            throw new BusinessException(ErrorCode.CONFLICT, "幂等记录缺少申请结果");
        }
        GroupApplication application = groupApplicationMapper.selectById(Long.valueOf(existing.getResultId()));
        if (application == null) {
            throw new BusinessException(ErrorCode.CONFLICT, "幂等记录对应的申请不存在");
        }
        if (!current.hasRole("ROOM_ADMIN") && !current.hasRole("SYSTEM_ADMIN")) {
            if (!application.getApplicantId().equals(current.getUserId())) {
                throw new BusinessException(ErrorCode.CONFLICT, "幂等记录对应的申请不存在");
            }
        }
        return toVoList(List.of(application)).get(0);
    }

    private GroupCancelVo replayCancel(ApiIdempotency existing, LoginUser current) {
        if (!"GROUP_APPLICATION".equals(existing.getResultType()) || existing.getResultId() == null) {
            throw new BusinessException(ErrorCode.CONFLICT, "幂等记录缺少申请结果");
        }
        GroupApplication application = groupApplicationMapper.selectById(Long.valueOf(existing.getResultId()));
        if (application == null || !application.getApplicantId().equals(current.getUserId())) {
            throw new BusinessException(ErrorCode.CONFLICT, "幂等记录对应的申请不存在");
        }
        return new GroupCancelVo(application.getId(), application.getStatus());
    }

    private boolean aligned(LocalDateTime time, int slotMinutes) {
        return time.getSecond() == 0 && time.getNano() == 0 && time.getMinute() % slotMinutes == 0;
    }

    private String nextReservationCode() {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS"));
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return "GRP" + timestamp + suffix;
    }

    private boolean intersectsRestWindow(LocalDateTime start, LocalDateTime end, CampusOperatingPolicy policy) {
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

    private String buildRulesSnapshot(RoomType type, CampusOperatingPolicy policy) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("typeCode", type.getTypeCode());
        snapshot.put("maxDurationMinutes", type.getMaxDurationMinutes());
        snapshot.put("slotMinutes", type.getSlotMinutes());
        snapshot.put("maxAdvanceDays", type.getMaxAdvanceDays());
        snapshot.put("dailyLimit", type.getDailyLimit());
        snapshot.put("cancelBeforeMinutes", type.getCancelBeforeMinutes());
        snapshot.put("passwordEarlyMinutes", type.getPasswordEarlyMinutes());
        snapshot.put("checkinDeadlineMinutes", type.getCheckinDeadlineMinutes());
        snapshot.put("receiptTtlSeconds", type.getReceiptTtlSeconds());
        snapshot.put("restStart", String.valueOf(policy.getRestStart()));
        snapshot.put("restEnd", String.valueOf(policy.getRestEnd()));
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("规则快照序列化失败", ex);
        }
    }

    private List<GroupApplicationVo> toVoList(List<GroupApplication> applications) {
        if (applications.isEmpty()) {
            return List.of();
        }
        Set<Long> roomIds = applications.stream().map(GroupApplication::getRoomId).collect(Collectors.toSet());
        Set<Long> userIds = applications.stream().map(GroupApplication::getApplicantId).collect(Collectors.toSet());
        Set<Long> applicationIds = applications.stream().map(GroupApplication::getId).collect(Collectors.toSet());
        Map<Long, String> roomNames = new HashMap<>();
        roomMapper.selectBatchIds(roomIds).forEach(room -> roomNames.put(room.getId(), room.getRoomName()));
        Map<Long, String> applicantNames = new HashMap<>();
        userMapper.selectBatchIds(userIds).forEach(user -> applicantNames.put(user.getId(), user.getDisplayName()));
        Map<Long, Long> reservationIds = new HashMap<>();
        reservationMapper.selectList(new QueryWrapper<Reservation>().select("id", "group_application_id")
                        .in("group_application_id", applicationIds))
                .forEach(item -> reservationIds.put(item.getGroupApplicationId(), item.getId()));
        List<GroupApplicationVo> result = new ArrayList<>(applications.size());
        for (GroupApplication application : applications) {
            GroupApplicationVo vo = new GroupApplicationVo();
            vo.setId(application.getId());
            vo.setRoomId(application.getRoomId());
            vo.setRoomName(roomNames.get(application.getRoomId()));
            vo.setApplicantName(applicantNames.get(application.getApplicantId()));
            vo.setGroupName(application.getGroupName());
            vo.setEventName(application.getEventName());
            vo.setExpectedPeople(application.getExpectedPeople());
            vo.setStartAt(application.getStartAt());
            vo.setEndAt(application.getEndAt());
            vo.setStatus(application.getStatus());
            vo.setReviewComment(application.getReviewComment());
            vo.setReservationId(reservationIds.get(application.getId()));
            vo.setCreatedAt(application.getCreatedAt());
            result.add(vo);
        }
        return result;
    }
}
