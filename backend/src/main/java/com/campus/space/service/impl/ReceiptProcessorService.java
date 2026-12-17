package com.campus.space.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.campus.space.mapper.AccessEventMapper;
import com.campus.space.mapper.AccessReceiptInboxMapper;
import com.campus.space.mapper.AccessRequestMapper;
import com.campus.space.mapper.ReservationMapper;
import com.campus.space.mapper.ReservationReviewMapper;
import com.campus.space.mapper.RoomMapper;
import com.campus.space.mapper.SysUserMapper;
import com.campus.space.pojo.AccessEvent;
import com.campus.space.pojo.AccessReceiptInbox;
import com.campus.space.pojo.AccessRequest;
import com.campus.space.pojo.Reservation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 按收件箱中的可信受理时刻处理回执：统一锁顺序 房间→用户→预约→请求；
 * 有效成功回执才完成签到（PENDING→IN_USE 且仅首次写 first_opened_at）；
 * 已取消、已完成、过期或已撤销的预约不会被回执恢复。
 */
@Service
public class ReceiptProcessorService {

    private static final Logger log = LoggerFactory.getLogger(ReceiptProcessorService.class);

    private final AccessReceiptInboxMapper inboxMapper;
    private final AccessRequestMapper accessRequestMapper;
    private final AccessEventMapper accessEventMapper;
    private final ReservationMapper reservationMapper;
    private final ReservationReviewMapper reviewMapper;
    private final RoomMapper roomMapper;
    private final SysUserMapper userMapper;

    public ReceiptProcessorService(AccessReceiptInboxMapper inboxMapper,
                                   AccessRequestMapper accessRequestMapper,
                                   AccessEventMapper accessEventMapper,
                                   ReservationMapper reservationMapper,
                                   RoomMapper roomMapper, SysUserMapper userMapper,
                                   ReservationReviewMapper reviewMapper) {
        this.inboxMapper = inboxMapper;
        this.accessRequestMapper = accessRequestMapper;
        this.accessEventMapper = accessEventMapper;
        this.reservationMapper = reservationMapper;
        this.reviewMapper = reviewMapper;
        this.roomMapper = roomMapper;
        this.userMapper = userMapper;
    }

    @Transactional
    public String process(Long inboxId) {
        AccessReceiptInbox inbox = inboxMapper.selectByInboxId(inboxId);
        if (inbox == null) {
            return "REJECTED";
        }
        AccessRequest snapshot = accessRequestMapper.selectById(inbox.getAccessRequestId());
        if (snapshot == null) {
            return "REJECTED";
        }
        // 统一锁顺序：房间 → 用户 → 预约 → 请求
        roomMapper.selectByIdForUpdate(snapshot.getRoomId());
        Reservation reservationSnapshot = snapshot.getReservationId() == null ? null
                : reservationMapper.selectById(snapshot.getReservationId());
        if (reservationSnapshot != null) {
            userMapper.selectByIdForUpdate(reservationSnapshot.getUserId());
        }
        Reservation reservation = reservationSnapshot == null ? null
                : reservationMapper.selectByIdForUpdate(reservationSnapshot.getId());
        AccessRequest request = accessRequestMapper.selectByIdForUpdate(snapshot.getId());
        if (!"RECEIVED".equals(inbox.getProcessingStatus())) {
            return request.getStatus();
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime admittedAt = inbox.getAdmittedAt();
        String result = inbox.getResult();

        if ("SUCCEEDED".equals(request.getStatus())) {
            markInbox(inbox.getId(), "APPLIED", null);
            return "SUCCEEDED";
        }
        if (!"PENDING".equals(request.getStatus())) {
            // 迟到回执留痕：请求已过期/撤销/失败/被拒时，只记录事件，不恢复预约或密码
            recordEvent(request.getId(), request.getStatus(), admittedAt, "RECEIPT_LATE");
            markInbox(inbox.getId(), "REJECTED", "REQUEST_" + request.getStatus());
            return request.getStatus();
        }
        if (admittedAt.isBefore(request.getVerificationAt())) {
            // 时间倒退时不能凭异常回执签到，也不能直接判定学生违约。
            if (reservation != null && "PENDING".equals(reservation.getStatus())) {
                reservationMapper.update(null, new UpdateWrapper<Reservation>()
                        .eq("id", reservation.getId()).eq("status", "PENDING").set("status", "REVIEW"));
                try {
                    reviewMapper.insertOpen(reservation.getId(), "RECEIPT_UNCERTAIN");
                } catch (DuplicateKeyException ignored) {
                    // 已存在待处理复核。
                }
            }
            finishRequest(request.getId(), "REVIEW", admittedAt, now);
            recordEvent(request.getId(), "REVIEW", admittedAt, "RECEIPT_BEFORE_VERIFICATION");
            markInbox(inbox.getId(), "REVIEW", "RECEIPT_BEFORE_VERIFICATION");
            return "REVIEW";
        }
        boolean withinValidity = request.getExpiresAt() != null && admittedAt.isBefore(request.getExpiresAt());
        if (!withinValidity) {
            finishRequest(request.getId(), "EXPIRED", admittedAt, now);
            recordEvent(request.getId(), "EXPIRED", admittedAt, "RECEIPT_EXPIRED");
            markInbox(inbox.getId(), "REJECTED", "EXPIRED");
            return "EXPIRED";
        }
        if ("FAILED".equals(result)) {
            finishRequest(request.getId(), "FAILED", admittedAt, now);
            recordEvent(request.getId(), "FAILED", admittedAt, "RECEIPT_FAILED");
            markInbox(inbox.getId(), "APPLIED", null);
            return "FAILED";
        }
        boolean reservationUsable = reservation != null
                && ("PENDING".equals(reservation.getStatus()) || "IN_USE".equals(reservation.getStatus()));
        if (!reservationUsable) {
            String rejection = reservation == null ? "RESERVATION_MISSING" : "RESERVATION_" + reservation.getStatus();
            finishRequest(request.getId(), "REVOKED", admittedAt, now);
            recordEvent(request.getId(), "REVOKED", admittedAt, rejection);
            markInbox(inbox.getId(), "REJECTED", rejection);
            return "REVOKED";
        }
        if ("PENDING".equals(reservation.getStatus())) {
            int updated = reservationMapper.update(null, new UpdateWrapper<Reservation>()
                    .eq("id", reservation.getId()).eq("status", "PENDING")
                    .set("status", "IN_USE")
                    .set("first_opened_at", admittedAt));
            if (updated == 0) {
                Reservation reread = reservationMapper.selectById(reservation.getId());
                if (reread == null || !"IN_USE".equals(reread.getStatus())) {
                    finishRequest(request.getId(), "REVOKED", admittedAt, now);
                    recordEvent(request.getId(), "REVOKED", admittedAt, "RESERVATION_STATE_CHANGED");
                    markInbox(inbox.getId(), "REJECTED", "RESERVATION_STATE_CHANGED");
                    return "REVOKED";
                }
            }
            log.info("首次签到成功: reservationId={}, requestId={}", reservation.getId(), request.getId());
        }
        finishRequest(request.getId(), "SUCCEEDED", admittedAt, now);
        recordEvent(request.getId(), "SUCCESS", admittedAt, null);
        markInbox(inbox.getId(), "APPLIED", null);
        return "SUCCEEDED";
    }

    private void finishRequest(Long requestId, String status, LocalDateTime admittedAt, LocalDateTime now) {
        accessRequestMapper.update(null, new UpdateWrapper<AccessRequest>()
                .eq("id", requestId).eq("status", "PENDING")
                .set("status", status)
                .set("receipt_received_at", admittedAt)
                .set("completed_at", now));
    }

    private void markInbox(Long inboxId, String processingStatus, String rejectionReason) {
        inboxMapper.update(null, new UpdateWrapper<AccessReceiptInbox>()
                .eq("id", inboxId)
                .set("processing_status", processingStatus)
                .set("rejection_reason", rejectionReason));
    }

    private void recordEvent(Long requestId, String outcome, LocalDateTime occurredAt, String reasonCode) {
        AccessEvent event = new AccessEvent();
        event.setAccessRequestId(requestId);
        event.setEventType("RECEIPT");
        event.setOutcome(outcome);
        event.setReasonCode(reasonCode);
        event.setOccurredAt(occurredAt);
        event.setIdempotencyKey("RECEIPT:" + requestId);
        try {
            accessEventMapper.insert(event);
        } catch (DuplicateKeyException ignored) {
            // 相同请求的事件只记录一次
        }
    }
}
