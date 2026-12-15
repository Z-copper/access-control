package com.campus.space.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import com.campus.space.common.PageData;
import com.campus.space.dto.PageQueryDto;
import com.campus.space.dto.ViolationRevokeDto;
import com.campus.space.mapper.ReservationMapper;
import com.campus.space.mapper.RoomMapper;
import com.campus.space.mapper.SysUserMapper;
import com.campus.space.mapper.ViolationRecordMapper;
import com.campus.space.pojo.ApiIdempotency;
import com.campus.space.pojo.Reservation;
import com.campus.space.pojo.Room;
import com.campus.space.pojo.ViolationRecord;
import com.campus.space.security.CurrentUser;
import com.campus.space.security.LoginUser;
import com.campus.space.service.AccessScopeService;
import com.campus.space.service.IdempotencyService;
import com.campus.space.service.ViolationService;
import com.campus.space.vo.ViolationRevokeVo;
import com.campus.space.vo.ViolationVo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 违约记录实现：学生仅见本人；管理员撤销需辖区、留痕、幂等。 */
@Service
public class ViolationServiceImpl implements ViolationService {

    private static final Logger log = LoggerFactory.getLogger(ViolationServiceImpl.class);

    private final ViolationRecordMapper violationMapper;
    private final ReservationMapper reservationMapper;
    private final RoomMapper roomMapper;
    private final SysUserMapper userMapper;
    private final IdempotencyService idempotencyService;
    private final AccessScopeService scope;

    public ViolationServiceImpl(ViolationRecordMapper violationMapper, ReservationMapper reservationMapper,
                                RoomMapper roomMapper, SysUserMapper userMapper,
                                IdempotencyService idempotencyService, AccessScopeService scope) {
        this.violationMapper = violationMapper;
        this.reservationMapper = reservationMapper;
        this.roomMapper = roomMapper;
        this.userMapper = userMapper;
        this.idempotencyService = idempotencyService;
        this.scope = scope;
    }

    @Override
    public PageData<ViolationVo> list(PageQueryDto query) {
        LoginUser current = CurrentUser.get();
        Page<ViolationRecord> page = violationMapper.selectPage(new Page<>(query.getPage(), query.getPageSize()),
                new QueryWrapper<ViolationRecord>().eq("user_id", current.getUserId())
                        .orderByDesc("occurred_at").orderByDesc("id"));
        List<ViolationVo> rows = page.getRecords().stream().map(this::toVo).toList();
        return new PageData<>(page.getTotal(), rows);
    }

    @Override
    @Transactional
    public ViolationRevokeVo revoke(Long violationId, ViolationRevokeDto dto, String idempotencyKey) {
        LoginUser current = CurrentUser.get();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", violationId);
        payload.put("body", dto);
        ApiIdempotency existing = idempotencyService.begin("violation.revoke", idempotencyKey, payload);
        if (existing != null) {
            return replay(existing, violationId);
        }
        ViolationRecord violation = violationMapper.selectById(violationId);
        if (violation == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "违约记录不存在");
        }
        Reservation reservationSnapshot = reservationMapper.selectById(violation.getReservationId());
        if (reservationSnapshot == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "违约关联的预约不存在");
        }
        Room room = roomMapper.selectById(reservationSnapshot.getRoomId());
        if (room == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "违约关联的房间不存在");
        }
        scope.requireRoomManageable(current, room);
        // 统一锁顺序：房间 → 用户 → 预约 → 违约
        roomMapper.selectByIdForUpdate(room.getId());
        userMapper.selectByIdForUpdate(violation.getUserId());
        reservationMapper.selectByIdForUpdate(reservationSnapshot.getId());
        ViolationRecord locked = violationMapper.selectByIdForUpdate(violationId);
        if (locked == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "违约记录不存在");
        }
        if ("REVOKED".equals(locked.getStatus())) {
            idempotencyService.complete(current, "violation.revoke", idempotencyKey,
                    "VIOLATION", String.valueOf(violationId));
            return new ViolationRevokeVo(locked.getId(), locked.getStatus(), locked.getHandledAt());
        }
        LocalDateTime now = LocalDateTime.now();
        violationMapper.update(null, new UpdateWrapper<ViolationRecord>()
                .eq("id", violationId).eq("status", "ACTIVE")
                .set("status", "REVOKED")
                .set("handled_by", current.getUserId())
                .set("handled_at", now)
                .set("handling_reason", dto.getReason().trim()));
        idempotencyService.complete(current, "violation.revoke", idempotencyKey,
                "VIOLATION", String.valueOf(violationId));
        log.info("管理员撤销违约: violationId={}, operator={}", violationId, current.getUserId());
        return new ViolationRevokeVo(violationId, "REVOKED", now);
    }

    private ViolationRevokeVo replay(ApiIdempotency existing, Long violationId) {
        if (!"VIOLATION".equals(existing.getResultType())
                || !String.valueOf(violationId).equals(existing.getResultId())) {
            throw new BusinessException(ErrorCode.CONFLICT, "幂等记录与当前请求不匹配，请更换 Idempotency-Key");
        }
        ViolationRecord violation = violationMapper.selectById(violationId);
        if (violation == null) {
            throw new BusinessException(ErrorCode.CONFLICT, "幂等记录对应的违约记录不存在");
        }
        return new ViolationRevokeVo(violation.getId(), violation.getStatus(), violation.getHandledAt());
    }

    private ViolationVo toVo(ViolationRecord record) {
        ViolationVo vo = new ViolationVo();
        vo.setId(record.getId());
        vo.setReservationId(record.getReservationId());
        vo.setType(record.getViolationType());
        vo.setStatus(record.getStatus());
        vo.setOccurredAt(record.getOccurredAt());
        vo.setHandledAt(record.getHandledAt());
        vo.setHandlingReason(record.getHandlingReason());
        return vo;
    }
}
