package com.campus.space.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import com.campus.space.common.PageData;
import com.campus.space.config.CampusProperties;
import com.campus.space.dto.AdminCancelDto;
import com.campus.space.dto.PasswordResetDto;
import com.campus.space.dto.ReservationCancelDto;
import com.campus.space.dto.ReservationCreateDto;
import com.campus.space.dto.ReservationQueryDto;
import com.campus.space.mapper.AccessRequestMapper;
import com.campus.space.mapper.BuildingMapper;
import com.campus.space.mapper.GroupApplicationMapper;
import com.campus.space.mapper.CampusOperatingPolicyMapper;
import com.campus.space.mapper.DoorLockMapper;
import com.campus.space.mapper.NoticeMessageMapper;
import com.campus.space.mapper.PasswordResetRecordMapper;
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
import com.campus.space.service.IdempotencyService;
import com.campus.space.service.PasswordDeriver;
import com.campus.space.service.ReservationService;
import com.campus.space.vo.CancelResultVo;
import com.campus.space.vo.FinishResultVo;
import com.campus.space.vo.PasswordResetResultVo;
import com.campus.space.vo.PasswordVo;
import com.campus.space.vo.ReservationVo;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** 个人预约服务实现：统一锁顺序（房间→用户→预约）、锁后复验、幂等与密码派生。 */
@Service
public class ReservationServiceImpl implements ReservationService {

    private static final Logger log = LoggerFactory.getLogger(ReservationServiceImpl.class);

    private final ReservationMapper reservationMapper;
    private final RoomMapper roomMapper;
    private final RoomTypeMapper roomTypeMapper;
    private final BuildingMapper buildingMapper;
    private final DoorLockMapper doorLockMapper;
    private final RoomOpenRuleMapper openRuleMapper;
    private final RoomExceptionMapper exceptionMapper;
    private final CampusOperatingPolicyMapper policyMapper;
    private final SysUserMapper userMapper;
    private final PasswordResetRecordMapper passwordResetRecordMapper;
    private final NoticeMessageMapper noticeMessageMapper;
    private final PasswordDeriver passwordDeriver;
    private final IdempotencyService idempotencyService;
    private final AccessScopeService scope;
    private final AccessRequestMapper accessRequestMapper;
    private final GroupApplicationMapper groupApplicationMapper;
    private final CampusProperties properties;
    private final ObjectMapper objectMapper;

    public ReservationServiceImpl(ReservationMapper reservationMapper, RoomMapper roomMapper,
                                  RoomTypeMapper roomTypeMapper, BuildingMapper buildingMapper,
                                  DoorLockMapper doorLockMapper, RoomOpenRuleMapper openRuleMapper,
                                  RoomExceptionMapper exceptionMapper, CampusOperatingPolicyMapper policyMapper,
                                  SysUserMapper userMapper, PasswordResetRecordMapper passwordResetRecordMapper,
                                  NoticeMessageMapper noticeMessageMapper, PasswordDeriver passwordDeriver,
                                  IdempotencyService idempotencyService, AccessScopeService scope,
                                  AccessRequestMapper accessRequestMapper,
                                  GroupApplicationMapper groupApplicationMapper,
                                  CampusProperties properties, ObjectMapper objectMapper) {
        this.reservationMapper = reservationMapper;
        this.roomMapper = roomMapper;
        this.roomTypeMapper = roomTypeMapper;
        this.buildingMapper = buildingMapper;
        this.doorLockMapper = doorLockMapper;
        this.openRuleMapper = openRuleMapper;
        this.exceptionMapper = exceptionMapper;
        this.policyMapper = policyMapper;
        this.userMapper = userMapper;
        this.passwordResetRecordMapper = passwordResetRecordMapper;
        this.noticeMessageMapper = noticeMessageMapper;
        this.passwordDeriver = passwordDeriver;
        this.idempotencyService = idempotencyService;
        this.scope = scope;
        this.accessRequestMapper = accessRequestMapper;
        this.groupApplicationMapper = groupApplicationMapper;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    // ------------------------------------------------------------ 创建

    @Override
    @Transactional
    public ReservationVo create(ReservationCreateDto dto, String idempotencyKey) {
        LoginUser current = CurrentUser.get();
        ApiIdempotency existing = idempotencyService.begin("reservation.create", idempotencyKey, dto);
        if (existing != null) {
            return replayCreate(existing, current);
        }
        LocalDateTime start = dto.getStartAt();
        LocalDateTime end = dto.getEndAt();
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
        if (!"STUDY".equals(type.getTypeCode())) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR, "个人预约仅支持自习间；活动室请提交团体申请");
        }
        int slotMinutes = type.getSlotMinutes() == null ? 30 : type.getSlotMinutes();
        int maxDuration = type.getMaxDurationMinutes() == null ? 240 : type.getMaxDurationMinutes();
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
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
                    "单次预约时长不能超过 " + maxDuration + " 分钟");
        }
        LocalDate today = LocalDate.now();
        LocalDate startDate = start.toLocalDate();
        int maxAdvance = type.getMaxAdvanceDays() == null ? 1 : type.getMaxAdvanceDays();
        if (startDate.isBefore(today) || startDate.isAfter(today.plusDays(maxAdvance))) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    maxAdvance == 1 ? "自习间只能预约今天和明天" : "超出可预约日期范围");
        }

        // 统一锁顺序：先锁房间，再锁用户；锁后重新读取并复验
        Room lockedRoom = roomMapper.selectByIdForUpdate(room.getId());
        if (lockedRoom == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "房间不存在");
        }
        SysUser lockedUser = userMapper.selectByIdForUpdate(current.getUserId());
        if (lockedUser == null || !"ENABLED".equals(lockedUser.getStatus())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "账号不可用");
        }
        Building building = buildingMapper.selectById(lockedRoom.getBuildingId());
        if (building == null || !"ENABLED".equals(building.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "楼栋已停用，暂不可预约");
        }
        if (!"OPEN".equals(lockedRoom.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "房间当前不可预约");
        }
        DoorLock lock = doorLockMapper.selectOne(new QueryWrapper<DoorLock>()
                .eq("room_id", lockedRoom.getId()));
        if (lock == null || !"NORMAL".equals(lock.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "门锁异常或停用，暂停新预约，请联系管理员");
        }
        CampusOperatingPolicy policy = policyMapper.selectOne(
                new QueryWrapper<CampusOperatingPolicy>().eq("id", 1));
        if (policy == null || policy.getRestStart() == null || policy.getRestEnd() == null) {
            throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE, "校园休息时间规则缺失，无法校验预约");
        }
        if (intersectsRestWindow(start, end, policy)) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "预约时段不得与校园休息时间（" + policy.getRestStart() + "—次日" + policy.getRestEnd() + "）重叠");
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
        if (reservationMapper.countRoomConflicts(lockedRoom.getId(), start, end) > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "所选时段已被预约");
        }
        if (reservationMapper.countUserConflicts(current.getUserId(), start, end) > 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "与本人其他预约时间冲突");
        }
        if (type.getDailyLimit() != null) {
            long used = reservationMapper.countDailyQuota(current.getUserId(), type.getId(),
                    startDate.atStartOfDay(), startDate.plusDays(1).atStartOfDay());
            if (used >= type.getDailyLimit()) {
                throw new BusinessException(ErrorCode.CONFLICT,
                        "已达当日预约上限（" + type.getDailyLimit() + " 次）");
            }
        }
        Reservation reservation = new Reservation();
        reservation.setReservationCode(nextReservationCode());
        reservation.setUserId(current.getUserId());
        reservation.setRoomId(lockedRoom.getId());
        reservation.setRoomTypeId(type.getId());
        reservation.setStartAt(start);
        reservation.setPlannedEndAt(end);
        reservation.setOccupancyEndAt(end);
        reservation.setPasswordVersion(0);
        reservation.setPasswordKeyId(properties.getPassword().getKeyId());
        reservation.setCancelDeadlineAt(start.minusMinutes(type.getCancelBeforeMinutes()));
        reservation.setPasswordValidFrom(start.minusMinutes(type.getPasswordEarlyMinutes()));
        reservation.setCheckinDeadlineAt(start.plusMinutes(type.getCheckinDeadlineMinutes()));
        reservation.setReceiptTtlSeconds(type.getReceiptTtlSeconds());
        reservation.setSlotMinutes(slotMinutes);
        reservation.setRulesSnapshot(buildRulesSnapshot(type, policy));
        reservation.setStatus("PENDING");
        reservationMapper.insert(reservation);
        idempotencyService.complete(current, "reservation.create", idempotencyKey,
                "RESERVATION", String.valueOf(reservation.getId()));
        log.info("创建预约: reservationId={}, roomId={}, userId={}, startAt={}, endAt={}",
                reservation.getId(), lockedRoom.getId(), current.getUserId(), start, end);
        return toVo(reservation, lockedRoom, type);
    }

    // ------------------------------------------------------------ 查询

    @Override
    public PageData<ReservationVo> list(ReservationQueryDto query) {
        LoginUser current = CurrentUser.get();
        QueryWrapper<Reservation> wrapper = new QueryWrapper<Reservation>()
                .eq("user_id", current.getUserId())
                .orderByDesc("start_at").orderByDesc("id");
        if (query.getStatus() != null && !query.getStatus().isBlank()) {
            wrapper.eq("status", query.getStatus());
        }
        Page<Reservation> page = reservationMapper.selectPage(
                new Page<>(query.getPage(), query.getPageSize()), wrapper);
        return new PageData<>(page.getTotal(), toVoList(page.getRecords()));
    }

    @Override
    public ReservationVo detail(Long reservationId) {
        LoginUser current = CurrentUser.get();
        Reservation reservation = requireOwned(reservationId, current);
        return toVoList(List.of(reservation)).get(0);
    }

    // ------------------------------------------------------------ 取消

    @Override
    @Transactional
    public CancelResultVo cancel(Long reservationId, ReservationCancelDto dto, String idempotencyKey) {
        LoginUser current = CurrentUser.get();
        ApiIdempotency existing = idempotencyService.begin("reservation.cancel", idempotencyKey, dto);
        if (existing != null) {
            return replayCancel(existing, reservationId, current, "RESERVATION_CANCEL");
        }
        Reservation reservation = requireOwned(reservationId, current);
        if ("CANCELLED".equals(reservation.getStatus())) {
            idempotencyService.complete(current, "reservation.cancel", idempotencyKey,
                    "RESERVATION_CANCEL", String.valueOf(reservationId));
            return new CancelResultVo(reservation.getId(), reservation.getStatus(), reservation.getCancelledAt());
        }
        if (!"PENDING".equals(reservation.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "当前状态的预约不可取消");
        }
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
        if (now.isAfter(reservation.getCancelDeadlineAt())) {
            throw new BusinessException(ErrorCode.DEADLINE_PASSED, "已超过取消截止时间，请联系房间管理员处理");
        }
        String reason = dto == null || dto.getReason() == null || dto.getReason().isBlank()
                ? "本人取消" : dto.getReason().trim();
        int updated = reservationMapper.update(null, new UpdateWrapper<Reservation>()
                .eq("id", reservationId).eq("status", "PENDING")
                .set("status", "CANCELLED")
                .set("cancelled_at", now)
                .set("cancelled_by", current.getUserId())
                .set("cancellation_reason", reason)
                .setSql("password_version = password_version + 1"));
        if (updated == 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "预约状态已变化，请刷新后重试");
        }
        revokePendingRequests(reservationId, now);
        syncGroupApplicationCancelled(reservation.getGroupApplicationId(), now, current.getUserId());
        idempotencyService.complete(current, "reservation.cancel", idempotencyKey,
                "RESERVATION_CANCEL", String.valueOf(reservationId));
        return new CancelResultVo(reservationId, "CANCELLED", now);
    }

    @Override
    @Transactional
    public CancelResultVo adminCancel(Long reservationId, AdminCancelDto dto, String idempotencyKey) {
        LoginUser current = CurrentUser.get();
        ApiIdempotency existing = idempotencyService.begin("reservation.admin.cancel", idempotencyKey, dto);
        if (existing != null) {
            return replayCancel(existing, reservationId, null, "RESERVATION_ADMIN_CANCEL");
        }
        Reservation reservation = reservationMapper.selectById(reservationId);
        if (reservation == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "预约不存在");
        }
        Room room = roomMapper.selectById(reservation.getRoomId());
        if (room == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "预约的房间不存在");
        }
        scope.requireRoomManageable(current, room);
        if ("CANCELLED".equals(reservation.getStatus())) {
            idempotencyService.complete(current, "reservation.admin.cancel", idempotencyKey,
                    "RESERVATION_ADMIN_CANCEL", String.valueOf(reservationId));
            return new CancelResultVo(reservation.getId(), reservation.getStatus(), reservation.getCancelledAt());
        }
        if (!"PENDING".equals(reservation.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "当前状态的预约不可由管理员取消");
        }
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
        reservationMapper.update(null, new UpdateWrapper<Reservation>()
                .eq("id", reservationId).eq("status", "PENDING")
                .set("status", "CANCELLED")
                .set("cancelled_at", now)
                .set("cancelled_by", current.getUserId())
                .set("cancellation_reason", "管理员取消：" + dto.getReason().trim())
                .setSql("password_version = password_version + 1"));
        revokePendingRequests(reservationId, now);
        syncGroupApplicationCancelled(reservation.getGroupApplicationId(), now, current.getUserId());
        idempotencyService.complete(current, "reservation.admin.cancel", idempotencyKey,
                "RESERVATION_ADMIN_CANCEL", String.valueOf(reservationId));
        log.info("管理员取消预约: reservationId={}, operator={}", reservationId, current.getUserId());
        return new CancelResultVo(reservationId, "CANCELLED", now);
    }

    // ------------------------------------------------------------ 密码

    @Override
    public PasswordVo password(Long reservationId) {
        LoginUser current = CurrentUser.get();
        Reservation reservation = requireOwned(reservationId, current);
        if (!"PENDING".equals(reservation.getStatus()) && !"IN_USE".equals(reservation.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "预约当前状态不可查看密码");
        }
        if (!LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS).isBefore(reservation.getOccupancyEndAt())) {
            throw new BusinessException(ErrorCode.CONFLICT, "预约已结束，密码已失效");
        }
        String password = passwordDeriver.derive(reservation.getId(), reservation.getPasswordVersion());
        return new PasswordVo(password, reservation.getPasswordValidFrom(), reservation.getOccupancyEndAt());
    }

    @Override
    @Transactional
    public PasswordResetResultVo resetPassword(Long reservationId, PasswordResetDto dto, String idempotencyKey) {
        LoginUser current = CurrentUser.get();
        ApiIdempotency existing = idempotencyService.begin("reservation.password.reset", idempotencyKey, dto);
        if (existing != null) {
            return replayReset(existing, reservationId);
        }
        Reservation reservation = reservationMapper.selectById(reservationId);
        if (reservation == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "预约不存在");
        }
        Room room = roomMapper.selectById(reservation.getRoomId());
        if (room == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "预约的房间不存在");
        }
        scope.requireRoomManageable(current, room);
        if (!"PENDING".equals(reservation.getStatus()) && !"IN_USE".equals(reservation.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "当前状态的预约不可重置密码");
        }
        if (!LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS).isBefore(reservation.getOccupancyEndAt())) {
            throw new BusinessException(ErrorCode.CONFLICT, "预约已结束，无需重置密码");
        }
        int oldVersion = reservation.getPasswordVersion() == null ? 0 : reservation.getPasswordVersion();
        int newVersion = passwordDeriver.nextDifferentVersion(reservation.getId(), oldVersion);
        reservationMapper.update(null, new UpdateWrapper<Reservation>()
                .eq("id", reservationId)
                .set("password_version", newVersion));
        passwordResetRecordMapper.insert(reservationId, current.getUserId(), newVersion, dto.getReason().trim());
        noticeMessageMapper.insert(reservation.getUserId(),
                "PASSWORD_RESET:" + reservationId + ":" + newVersion,
                "PASSWORD_RESET", reservationId,
                "您的预约开门密码已被管理员重置，请前往“我的预约”查看新密码。通知不包含密码。");
        idempotencyService.complete(current, "reservation.password.reset", idempotencyKey,
                "PASSWORD_RESET", String.valueOf(reservationId));
        log.info("重置预约密码: reservationId={}, operator={}, newVersion={}",
                reservationId, current.getUserId(), newVersion);
        return new PasswordResetResultVo(reservationId, newVersion, LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS));
    }

    // ------------------------------------------------------------ 提前结束

    @Override
    @Transactional
    public FinishResultVo finish(Long reservationId) {
        LoginUser current = CurrentUser.get();
        Reservation owned = requireOwned(reservationId, current);
        Room room = roomMapper.selectByIdForUpdate(owned.getRoomId());
        if (room == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "预约的房间不存在");
        }
        userMapper.selectByIdForUpdate(owned.getUserId());
        Reservation reservation = reservationMapper.selectByIdForUpdate(reservationId);
        if (reservation == null || !reservation.getUserId().equals(current.getUserId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "预约不存在");
        }
        if ("COMPLETED".equals(reservation.getStatus())) {
            return new FinishResultVo(reservation.getId(), reservation.getStatus(),
                    reservation.getActualEndAt(), reservation.getOccupancyEndAt());
        }
        if (!"IN_USE".equals(reservation.getStatus())) {
            throw new BusinessException(ErrorCode.CONFLICT, "仅使用中的预约可提前结束");
        }
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);
        int slotMinutes = reservation.getSlotMinutes() == null ? 30 : reservation.getSlotMinutes();
        LocalDateTime actualEnd = now.isBefore(reservation.getOccupancyEndAt())
                ? now : reservation.getOccupancyEndAt();
        LocalDateTime boundary = ceilToSlot(now, slotMinutes);
        if (boundary.isBefore(reservation.getStartAt())) {
            boundary = reservation.getStartAt();
        }
        if (boundary.isAfter(reservation.getOccupancyEndAt())) {
            boundary = reservation.getOccupancyEndAt();
        }
        reservationMapper.update(null, new UpdateWrapper<Reservation>()
                .eq("id", reservationId).eq("status", "IN_USE")
                .set("status", "COMPLETED")
                .set("actual_end_at", actualEnd)
                .set("occupancy_end_at", boundary));
        revokePendingRequests(reservationId, now);
        log.info("提前结束: reservationId={}, actualEndAt={}, occupancyEndAt={}",
                reservationId, actualEnd, boundary);
        return new FinishResultVo(reservationId, "COMPLETED", actualEnd, boundary);
    }

    private LocalDateTime ceilToSlot(LocalDateTime time, int slotMinutes) {
        LocalDateTime dayStart = time.toLocalDate().atStartOfDay();
        long minutes = Duration.between(dayStart, time).toMinutes();
        if (time.getSecond() != 0 || time.getNano() != 0) {
            minutes += 1;
        }
        long remainder = minutes % slotMinutes;
        long ceil = remainder == 0 ? minutes : minutes + (slotMinutes - remainder);
        return dayStart.plusMinutes(ceil);
    }

    private void syncGroupApplicationCancelled(Long groupApplicationId, LocalDateTime now, Long actorId) {
        if (groupApplicationId == null) {
            return;
        }
        groupApplicationMapper.update(null, new UpdateWrapper<GroupApplication>()
                .eq("id", groupApplicationId).eq("status", "APPROVED")
                .set("status", "CANCELLED")
                .set("cancelled_at", now)
                .set("cancelled_by", actorId));
    }

    private void revokePendingRequests(Long reservationId, LocalDateTime now) {
        accessRequestMapper.update(null, new UpdateWrapper<AccessRequest>()
                .eq("reservation_id", reservationId).eq("status", "PENDING")
                .set("status", "REVOKED")
                .set("completed_at", now));
    }

    // ------------------------------------------------------------ 重放与工具

    private ReservationVo replayCreate(ApiIdempotency existing, LoginUser current) {
        if (!"RESERVATION".equals(existing.getResultType()) || existing.getResultId() == null) {
            throw new BusinessException(ErrorCode.CONFLICT, "幂等记录缺少预约结果");
        }
        Reservation reservation = reservationMapper.selectById(Long.valueOf(existing.getResultId()));
        if (reservation == null || !reservation.getUserId().equals(current.getUserId())) {
            throw new BusinessException(ErrorCode.CONFLICT, "幂等记录对应的预约不存在");
        }
        return toVoList(List.of(reservation)).get(0);
    }

    private CancelResultVo replayCancel(ApiIdempotency existing, Long reservationId, LoginUser current,
                                        String expectedResultType) {
        if (!expectedResultType.equals(existing.getResultType())
                || !String.valueOf(reservationId).equals(existing.getResultId())) {
            throw new BusinessException(ErrorCode.CONFLICT, "幂等记录与当前请求不匹配，请更换 Idempotency-Key");
        }
        Reservation reservation = reservationMapper.selectById(reservationId);
        if (reservation == null || (current != null && !reservation.getUserId().equals(current.getUserId()))) {
            throw new BusinessException(ErrorCode.CONFLICT, "幂等记录对应的预约不存在");
        }
        return new CancelResultVo(reservation.getId(), reservation.getStatus(), reservation.getCancelledAt());
    }

    private PasswordResetResultVo replayReset(ApiIdempotency existing, Long reservationId) {
        if (!"PASSWORD_RESET".equals(existing.getResultType())
                || !String.valueOf(reservationId).equals(existing.getResultId())) {
            throw new BusinessException(ErrorCode.CONFLICT, "幂等记录与当前请求不匹配，请更换 Idempotency-Key");
        }
        Reservation reservation = reservationMapper.selectById(reservationId);
        if (reservation == null) {
            throw new BusinessException(ErrorCode.CONFLICT, "幂等记录对应的预约不存在");
        }
        return new PasswordResetResultVo(reservationId, reservation.getPasswordVersion(), LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS));
    }

    private Reservation requireOwned(Long reservationId, LoginUser current) {
        Reservation reservation = reservationMapper.selectById(reservationId);
        if (reservation == null || !reservation.getUserId().equals(current.getUserId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "预约不存在");
        }
        return reservation;
    }

    private boolean aligned(LocalDateTime time, int slotMinutes) {
        return time.getSecond() == 0 && time.getNano() == 0 && time.getMinute() % slotMinutes == 0;
    }

    private String nextReservationCode() {
        String timestamp = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS).format(DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS"));
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase();
        return "RES" + timestamp + suffix;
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

    private List<ReservationVo> toVoList(List<Reservation> reservations) {
        if (reservations.isEmpty()) {
            return List.of();
        }
        Set<Long> roomIds = reservations.stream().map(Reservation::getRoomId).collect(Collectors.toSet());
        Set<Long> typeIds = reservations.stream().map(Reservation::getRoomTypeId).collect(Collectors.toSet());
        Map<Long, Room> rooms = new HashMap<>();
        roomMapper.selectBatchIds(roomIds).forEach(room -> rooms.put(room.getId(), room));
        Map<Long, String> typeCodes = new HashMap<>();
        roomTypeMapper.selectBatchIds(typeIds).forEach(type -> typeCodes.put(type.getId(), type.getTypeCode()));
        List<ReservationVo> result = new ArrayList<>(reservations.size());
        for (Reservation reservation : reservations) {
            Room room = rooms.get(reservation.getRoomId());
            result.add(toVo(reservation, room, typeCodes.get(reservation.getRoomTypeId())));
        }
        return result;
    }

    private ReservationVo toVo(Reservation reservation, Room room, RoomType type) {
        return toVo(reservation, room, type == null ? null : type.getTypeCode());
    }

    private ReservationVo toVo(Reservation reservation, Room room, String roomTypeCode) {
        ReservationVo vo = new ReservationVo();
        vo.setId(reservation.getId());
        vo.setRoomId(reservation.getRoomId());
        vo.setRoomName(room == null ? null : room.getRoomName());
        vo.setRoomType(roomTypeCode);
        vo.setStartAt(reservation.getStartAt());
        vo.setPlannedEndAt(reservation.getPlannedEndAt());
        vo.setOccupancyEndAt(reservation.getOccupancyEndAt());
        vo.setActualEndAt(reservation.getActualEndAt());
        vo.setStatus(reservation.getStatus());
        vo.setCancelDeadlineAt(reservation.getCancelDeadlineAt());
        return vo;
    }
}
