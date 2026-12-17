package com.campus.space.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import com.campus.space.common.PageData;
import com.campus.space.config.CampusProperties;
import com.campus.space.dto.UnlockRecordQueryDto;
import com.campus.space.dto.UnlockResultDto;
import com.campus.space.dto.UnlockVerificationDto;
import com.campus.space.mapper.AccessRequestMapper;
import com.campus.space.mapper.AdminBuildingMapper;
import com.campus.space.mapper.BuildingMapper;
import com.campus.space.mapper.CampusOperatingPolicyMapper;
import com.campus.space.mapper.DoorLockMapper;
import com.campus.space.mapper.ReservationMapper;
import com.campus.space.mapper.RoomMapper;
import com.campus.space.mapper.SysUserMapper;
import com.campus.space.mapper.UnlockRecordMapper;
import com.campus.space.pojo.AccessRequest;
import com.campus.space.pojo.Building;
import com.campus.space.pojo.CampusOperatingPolicy;
import com.campus.space.pojo.DoorLock;
import com.campus.space.pojo.Reservation;
import com.campus.space.pojo.Room;
import com.campus.space.security.CurrentUser;
import com.campus.space.security.LoginUser;
import com.campus.space.service.AccessService;
import com.campus.space.service.DeviceCredentialService;
import com.campus.space.service.PasswordDeriver;
import com.campus.space.service.UnlockReceiptService;
import com.campus.space.vo.UnlockRecordVo;
import com.campus.space.vo.UnlockResultVo;
import com.campus.space.vo.UnlockVerificationVo;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 门禁验证与使用记录查询实现。 */
@Service
public class AccessServiceImpl implements AccessService {

    private static final int MAX_FAILED_PASSWORD = 5;
    private static final long LOCK_MINUTES = 5;
    private static final int DEFAULT_RECEIPT_TTL = 30;

    private final DeviceCredentialService deviceCredentialService;
    private final UnlockReceiptService unlockReceiptService;
    private final RoomMapper roomMapper;
    private final DoorLockMapper doorLockMapper;
    private final BuildingMapper buildingMapper;
    private final CampusOperatingPolicyMapper policyMapper;
    private final ReservationMapper reservationMapper;
    private final AccessRequestMapper accessRequestMapper;
    private final SysUserMapper userMapper;
    private final PasswordDeriver passwordDeriver;
    private final UnlockRecordMapper unlockRecordMapper;
    private final AdminBuildingMapper adminBuildingMapper;
    private final CampusProperties properties;

    public AccessServiceImpl(DeviceCredentialService deviceCredentialService,
                             UnlockReceiptService unlockReceiptService,
                             RoomMapper roomMapper, DoorLockMapper doorLockMapper,
                             BuildingMapper buildingMapper, CampusOperatingPolicyMapper policyMapper,
                             ReservationMapper reservationMapper, AccessRequestMapper accessRequestMapper,
                             SysUserMapper userMapper, PasswordDeriver passwordDeriver,
                             UnlockRecordMapper unlockRecordMapper, AdminBuildingMapper adminBuildingMapper,
                             CampusProperties properties) {
        this.deviceCredentialService = deviceCredentialService;
        this.unlockReceiptService = unlockReceiptService;
        this.roomMapper = roomMapper;
        this.doorLockMapper = doorLockMapper;
        this.buildingMapper = buildingMapper;
        this.policyMapper = policyMapper;
        this.reservationMapper = reservationMapper;
        this.accessRequestMapper = accessRequestMapper;
        this.userMapper = userMapper;
        this.passwordDeriver = passwordDeriver;
        this.unlockRecordMapper = unlockRecordMapper;
        this.adminBuildingMapper = adminBuildingMapper;
        this.properties = properties;
    }

    @Override
    public UnlockResultVo receipt(String deviceCode, String credential, UnlockResultDto dto) {
        return unlockReceiptService.receipt(deviceCode, credential, dto);
    }

    @Override
    @Transactional
    public UnlockVerificationVo verify(String deviceCode, String credential, UnlockVerificationDto dto) {
        DoorLock device = deviceCredentialService.authenticate(deviceCode, credential);
        Room room = device.getRoomId() == null ? null : roomMapper.selectById(device.getRoomId());
        if (room == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "设备未绑定房间");
        }
        String requestId = dto.getRequestId().trim();
        byte[] fingerprint = fingerprint(device.getId(), requestId, dto.getPassword());
        AccessRequest existing = accessRequestMapper.selectByDeviceRequest(device.getId(), requestId);
        if (existing != null) {
            return replayVerification(existing, fingerprint, requestId, dto.getPassword());
        }
        LocalDateTime now = LocalDateTime.now().truncatedTo(java.time.temporal.ChronoUnit.MILLIS);
        Room lockedRoom = roomMapper.selectByIdForUpdate(room.getId());
        if (lockedRoom == null) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "房间不存在");
        }
        DoorLock lockedDevice = doorLockMapper.selectByIdForUpdate(device.getId());

        // 并发请求等待房间锁后必须当前读，避免可重复读快照看不到已提交的同编号请求。
        existing = accessRequestMapper.selectByDeviceRequestForUpdate(device.getId(), requestId);
        if (existing != null) {
            return replayVerification(existing, fingerprint, requestId, dto.getPassword());
        }

        CampusOperatingPolicy policy = policyMapper.selectOne(
                new QueryWrapper<CampusOperatingPolicy>().eq("id", 1));
        if (policy == null || policy.getRestStart() == null || policy.getRestEnd() == null) {
            throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE, "校园休息时间规则缺失，无法验证");
        }
        if (isRestNow(now, policy)) {
            return denied(lockedDevice, lockedRoom, requestId, fingerprint, "REST_HOURS", null, now);
        }
        Building building = buildingMapper.selectById(lockedRoom.getBuildingId());
        if (building == null || !"ENABLED".equals(building.getStatus())) {
            return denied(lockedDevice, lockedRoom, requestId, fingerprint, "BUILDING_DISABLED", null, now);
        }
        if (!"OPEN".equals(lockedRoom.getStatus())) {
            return denied(lockedDevice, lockedRoom, requestId, fingerprint, "ROOM_UNAVAILABLE", null, now);
        }
        if (!"NORMAL".equals(lockedDevice.getStatus())) {
            return denied(lockedDevice, lockedRoom, requestId, fingerprint, "DEVICE_NOT_NORMAL", null, now);
        }
        if (lockedDevice.getLockedUntil() != null && lockedDevice.getLockedUntil().isAfter(now)) {
            return denied(lockedDevice, lockedRoom, requestId, fingerprint, "DEVICE_LOCKED", null, now);
        }

        List<Reservation> reservations = reservationMapper.selectList(new QueryWrapper<Reservation>()
                .eq("room_id", lockedRoom.getId()).in("status", "PENDING", "IN_USE"));
        List<Reservation> timeWindow = new ArrayList<>();
        for (Reservation reservation : reservations) {
            boolean inWindow = inPasswordWindow(reservation, now);
            if (inWindow) {
                timeWindow.add(reservation);
            }
        }
        if (timeWindow.isEmpty()) {
            return denied(lockedDevice, lockedRoom, requestId, fingerprint, "NO_ACTIVE_RESERVATION", null, now);
        }
        List<Reservation> matched = timeWindow.stream().filter(reservation ->
                passwordDeriver.derive(reservation.getId(),
                        reservation.getPasswordVersion() == null ? 0 : reservation.getPasswordVersion())
                        .equals(dto.getPassword())).toList();
        if (matched.isEmpty()) {
            recordFailedPassword(lockedDevice, now);
            return denied(lockedDevice, lockedRoom, requestId, fingerprint, "PASSWORD_INVALID", null, now);
        }
        if (matched.size() > 1) {
            return denied(lockedDevice, lockedRoom, requestId, fingerprint, "AMBIGUOUS_MATCH", null, now);
        }
        Reservation candidate = lockedUserAndReservation(matched.get(0));
        if (candidate == null || !inPasswordWindow(candidate, now)) {
            return denied(lockedDevice, lockedRoom, requestId, fingerprint, "NO_ACTIVE_RESERVATION", null, now);
        }
        String expected = passwordDeriver.derive(candidate.getId(),
                candidate.getPasswordVersion() == null ? 0 : candidate.getPasswordVersion());
        if (!expected.equals(dto.getPassword())) {
            recordFailedPassword(lockedDevice, now);
            return denied(lockedDevice, lockedRoom, requestId, fingerprint, "PASSWORD_INVALID", candidate.getId(), now);
        }
        if (reservationMapper.countPreviousOccupied(lockedRoom.getId(), candidate.getId(),
                candidate.getStartAt(), now) > 0) {
            return denied(lockedDevice, lockedRoom, requestId, fingerprint, "PREVIOUS_OCCUPIED",
                    candidate.getId(), now);
        }
        doorLockMapper.update(null, new UpdateWrapper<DoorLock>()
                .eq("id", lockedDevice.getId())
                .set("failed_password_count", 0)
                .set("locked_until", null));
        int ttl = candidate.getReceiptTtlSeconds() == null ? DEFAULT_RECEIPT_TTL : candidate.getReceiptTtlSeconds();
        LocalDateTime expiresAt = now.plusSeconds(ttl);
        if (expiresAt.isAfter(candidate.getOccupancyEndAt())) {
            expiresAt = candidate.getOccupancyEndAt();
        }
        AccessRequest request = new AccessRequest();
        request.setDeviceId(lockedDevice.getId());
        request.setRoomId(lockedRoom.getId());
        request.setExternalRequestId(requestId);
        request.setReservationId(candidate.getId());
        request.setVerificationAt(now);
        request.setExpiresAt(expiresAt);
        request.setStatus("PENDING");
        request.setRequestFingerprint(fingerprint);
        request.setFingerprintKeyVersion(1);
        try {
            accessRequestMapper.insert(request);
        } catch (DuplicateKeyException ex) {
            AccessRequest clash = accessRequestMapper.selectByDeviceRequest(lockedDevice.getId(), requestId);
            if (clash != null) {
                return replayVerification(clash, fingerprint, requestId, dto.getPassword());
            }
            throw ex;
        }
        return new UnlockVerificationVo(requestId, true, expiresAt);
    }

    @Override
    public PageData<UnlockRecordVo> records(UnlockRecordQueryDto query) {
        LoginUser current = CurrentUser.get();
        Long ownUserId = null;
        List<Long> roomIds = null;
        if (!current.hasRole("SYSTEM_ADMIN")) {
            if (current.hasRole("ROOM_ADMIN")) {
                List<Long> buildings = adminBuildingMapper.selectBuildingIds(current.getUserId());
                if (buildings.isEmpty()) {
                    return new PageData<>(0, List.of());
                }
                roomIds = roomMapper.selectList(new QueryWrapper<Room>().select("id")
                                .in("building_id", buildings)).stream().map(Room::getId).toList();
                if (roomIds.isEmpty()) {
                    return new PageData<>(0, List.of());
                }
            } else {
                ownUserId = current.getUserId();
            }
        }
        long total = unlockRecordMapper.count(query.getReservationId(), ownUserId, roomIds);
        if (total == 0) {
            return new PageData<>(0, List.of());
        }
        int offset = Math.max(0, (query.getPage() - 1) * query.getPageSize());
        List<UnlockRecordVo> rows = unlockRecordMapper.selectPage(query.getReservationId(), ownUserId,
                roomIds, offset, query.getPageSize());
        return new PageData<>(total, rows);
    }

    // ------------------------------------------------------------ 内部工具

    private Reservation lockedUserAndReservation(Reservation snapshot) {
        userMapper.selectByIdForUpdate(snapshot.getUserId());
        return reservationMapper.selectByIdForUpdate(snapshot.getId());
    }

    private boolean inPasswordWindow(Reservation reservation, LocalDateTime now) {
        if (now.isBefore(reservation.getPasswordValidFrom())) {
            return false;
        }
        if ("PENDING".equals(reservation.getStatus())) {
            return now.isBefore(reservation.getCheckinDeadlineAt());
        }
        if ("IN_USE".equals(reservation.getStatus())) {
            return now.isBefore(reservation.getOccupancyEndAt());
        }
        return false;
    }

    private boolean isRestNow(LocalDateTime now, CampusOperatingPolicy policy) {
        LocalTime time = now.toLocalTime();
        return !time.isBefore(policy.getRestStart()) || time.isBefore(policy.getRestEnd());
    }

    private UnlockVerificationVo replayVerification(AccessRequest existing, byte[] fingerprint, String requestId,
                                                     String password) {
        if (existing.getFingerprintKeyVersion() == null || existing.getRequestFingerprint() == null
                || !Arrays.equals(existing.getRequestFingerprint(), fingerprint)) {
            throw new BusinessException(ErrorCode.CONFLICT, "同一请求编号的验证内容不一致");
        }
        // 重试只能复用尚未消费的授权，不能延长原回执期限或绕过当前状态。
        if (!"PENDING".equals(existing.getStatus()) || existing.getReservationId() == null) {
            return new UnlockVerificationVo(requestId, false, null);
        }
        Room room = roomMapper.selectByIdForUpdate(existing.getRoomId());
        DoorLock device = doorLockMapper.selectByIdForUpdate(existing.getDeviceId());
        Reservation snapshot = reservationMapper.selectById(existing.getReservationId());
        Reservation reservation = snapshot == null ? null : lockedUserAndReservation(snapshot);
        AccessRequest current = accessRequestMapper.selectByIdForUpdate(existing.getId());
        LocalDateTime now = LocalDateTime.now();
        CampusOperatingPolicy policy = policyMapper.selectOne(new QueryWrapper<CampusOperatingPolicy>().eq("id", 1));
        Building building = room == null ? null : buildingMapper.selectById(room.getBuildingId());
        boolean allowed = current != null && "PENDING".equals(current.getStatus())
                && current.getExpiresAt() != null && now.isBefore(current.getExpiresAt())
                && room != null && "OPEN".equals(room.getStatus())
                && building != null && "ENABLED".equals(building.getStatus())
                && device != null && "NORMAL".equals(device.getStatus())
                && room.getId().equals(device.getRoomId())
                && (device.getLockedUntil() == null || !device.getLockedUntil().isAfter(now))
                && policy != null && policy.getRestStart() != null && policy.getRestEnd() != null
                && !isRestNow(now, policy) && reservation != null && inPasswordWindow(reservation, now)
                && passwordDeriver.derive(reservation.getId(), reservation.getPasswordVersion() == null
                        ? 0 : reservation.getPasswordVersion()).equals(password)
                && reservationMapper.countPreviousOccupied(room.getId(), reservation.getId(),
                        reservation.getStartAt(), now) == 0;
        return new UnlockVerificationVo(requestId, allowed, allowed ? existing.getExpiresAt() : null);
    }

    private UnlockVerificationVo denied(DoorLock device, Room room, String requestId, byte[] fingerprint,
                                        String reason, Long reservationId, LocalDateTime now) {
        AccessRequest request = new AccessRequest();
        request.setDeviceId(device.getId());
        request.setRoomId(room.getId());
        request.setExternalRequestId(requestId);
        request.setReservationId(reservationId);
        request.setVerificationAt(now);
        request.setStatus("DENIED");
        request.setDenialReason(reason);
        request.setRequestFingerprint(fingerprint);
        request.setFingerprintKeyVersion(1);
        try {
            accessRequestMapper.insert(request);
        } catch (DuplicateKeyException ex) {
            AccessRequest clash = accessRequestMapper.selectByDeviceRequest(device.getId(), requestId);
            if (clash != null) {
                return replayVerification(clash, fingerprint, requestId, null);
            }
            throw ex;
        }
        return new UnlockVerificationVo(requestId, false, null);
    }

    private void recordFailedPassword(DoorLock device, LocalDateTime now) {
        int count = (device.getFailedPasswordCount() == null ? 0 : device.getFailedPasswordCount()) + 1;
        UpdateWrapper<DoorLock> update = new UpdateWrapper<DoorLock>().eq("id", device.getId());
        if (count >= MAX_FAILED_PASSWORD) {
            update.set("failed_password_count", 0)
                    .set("locked_until", now.plusMinutes(LOCK_MINUTES));
        } else {
            update.set("failed_password_count", count);
        }
        doorLockMapper.update(null, update);
    }

    private byte[] fingerprint(Long deviceId, String requestId, String password) {
        String secret = properties.getPassword().getSecret();
        if (secret == null || secret.isBlank()) {
            secret = properties.getJwt().getSecret();
        }
        if (secret == null || secret.isBlank()) {
            throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE,
                    "请求指纹密钥未配置（PASSWORD_DERIVE_SECRET 或 JWT_SECRET）");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return mac.doFinal((deviceId + "|" + requestId + "|" + password)
                    .getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalStateException("验证请求指纹计算失败", ex);
        }
    }
}
