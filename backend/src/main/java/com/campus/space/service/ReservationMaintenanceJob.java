package com.campus.space.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.campus.space.mapper.AccessReceiptInboxMapper;
import com.campus.space.mapper.AiReservationDraftMapper;
import com.campus.space.mapper.AccessRequestMapper;
import com.campus.space.mapper.DoorLockMapper;
import com.campus.space.mapper.GroupApplicationMapper;
import com.campus.space.mapper.LockIncidentQueryMapper;
import com.campus.space.mapper.ReservationMapper;
import com.campus.space.mapper.ReservationReviewMapper;
import com.campus.space.mapper.RoomMapper;
import com.campus.space.mapper.SysUserMapper;
import com.campus.space.mapper.ViolationRecordMapper;
import com.campus.space.pojo.AccessRequest;
import com.campus.space.pojo.AiReservationDraft;
import com.campus.space.pojo.DoorLock;
import com.campus.space.pojo.GroupApplication;
import com.campus.space.pojo.Reservation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 定时维护：过期验证请求、未到场判定（含等待有效回执规则与门锁故障转人工核实）、到期结算。
 * 每个预约在独立事务中处理，并通过统一锁顺序与条件更新保证可重复执行。
 */
@Component
public class ReservationMaintenanceJob {

    private static final Logger log = LoggerFactory.getLogger(ReservationMaintenanceJob.class);

    private final ReservationMapper reservationMapper;
    private final AccessRequestMapper accessRequestMapper;
    private final AccessReceiptInboxMapper inboxMapper;
    private final DoorLockMapper doorLockMapper;
    private final LockIncidentQueryMapper incidentMapper;
    private final ReservationReviewMapper reviewMapper;
    private final ViolationRecordMapper violationMapper;
    private final RoomMapper roomMapper;
    private final SysUserMapper userMapper;
    private final GroupApplicationMapper groupApplicationMapper;
    private final AiReservationDraftMapper aiDraftMapper;
    private final TransactionTemplate transactionTemplate;
    private final boolean enabled;

    public ReservationMaintenanceJob(ReservationMapper reservationMapper,
                                     AccessRequestMapper accessRequestMapper,
                                     AccessReceiptInboxMapper inboxMapper,
                                     DoorLockMapper doorLockMapper,
                                     LockIncidentQueryMapper incidentMapper,
                                     ReservationReviewMapper reviewMapper,
                                     ViolationRecordMapper violationMapper,
                                     RoomMapper roomMapper, SysUserMapper userMapper,
                                     GroupApplicationMapper groupApplicationMapper,
                                     AiReservationDraftMapper aiDraftMapper,
                                     TransactionTemplate transactionTemplate,
                                     @Value("${campus.jobs.enabled:true}") boolean enabled) {
        this.reservationMapper = reservationMapper;
        this.accessRequestMapper = accessRequestMapper;
        this.inboxMapper = inboxMapper;
        this.doorLockMapper = doorLockMapper;
        this.incidentMapper = incidentMapper;
        this.reviewMapper = reviewMapper;
        this.violationMapper = violationMapper;
        this.roomMapper = roomMapper;
        this.userMapper = userMapper;
        this.groupApplicationMapper = groupApplicationMapper;
        this.aiDraftMapper = aiDraftMapper;
        this.transactionTemplate = transactionTemplate;
        this.enabled = enabled;
    }

    @Scheduled(fixedDelayString = "${campus.jobs.fixed-delay-ms:30000}",
            initialDelayString = "${campus.jobs.fixed-delay-ms:30000}")
    public void scheduledRun() {
        if (!enabled) {
            return;
        }
        try {
            runOnce();
        } catch (Exception ex) {
            log.error("预约维护任务执行失败: {}", ex.getMessage(), ex);
        }
    }

    /** 可重复执行的一次维护：返回处理统计。 */
    public void runOnce() {
        LocalDateTime now = LocalDateTime.now();
        int expired = accessRequestMapper.update(null, new UpdateWrapper<AccessRequest>()
                .eq("status", "PENDING").le("expires_at", now)
                .set("status", "EXPIRED").set("completed_at", now));
        if (expired > 0) {
            log.info("过期验证请求 {} 条", expired);
        }
        List<Reservation> dueNoShow = reservationMapper.selectList(new QueryWrapper<Reservation>()
                .select("id").eq("status", "PENDING").le("checkin_deadline_at", now)
                .orderByAsc("id").last("LIMIT 100"));
        for (Reservation reservation : dueNoShow) {
            transactionTemplate.executeWithoutResult(status -> handleNoShow(reservation.getId(), now));
        }
        groupApplicationMapper.update(null, new UpdateWrapper<GroupApplication>()
                .eq("status", "APPROVED").le("end_at", now).set("status", "COMPLETED"));
        aiDraftMapper.update(null, new UpdateWrapper<AiReservationDraft>()
                .eq("status", "PENDING").lt("expires_at", now).set("status", "EXPIRED"));
        List<Reservation> dueExpiry = reservationMapper.selectList(new QueryWrapper<Reservation>()
                .select("id").eq("status", "IN_USE").le("occupancy_end_at", now)
                .orderByAsc("id").last("LIMIT 100"));
        for (Reservation reservation : dueExpiry) {
            transactionTemplate.executeWithoutResult(status -> handleExpiry(reservation.getId(), now));
        }
    }

    private void handleNoShow(Long reservationId, LocalDateTime now) {
        Reservation snapshot = reservationMapper.selectById(reservationId);
        if (snapshot == null) {
            return;
        }
        roomMapper.selectByIdForUpdate(snapshot.getRoomId());
        userMapper.selectByIdForUpdate(snapshot.getUserId());
        Reservation reservation = reservationMapper.selectByIdForUpdate(reservationId);
        if (reservation == null || !"PENDING".equals(reservation.getStatus())
                || reservation.getCheckinDeadlineAt().isAfter(now)) {
            return;
        }
        if (accessRequestMapper.countValidPending(reservationId, now) > 0) {
            return;
        }
        if (inboxMapper.countReceivedForReservation(reservationId) > 0) {
            return;
        }
        DoorLock lock = doorLockMapper.selectOne(new QueryWrapper<DoorLock>()
                .eq("room_id", reservation.getRoomId()));
        boolean fault = lock == null || !"NORMAL".equals(lock.getStatus())
                || incidentMapper.countOpenByRoom(reservation.getRoomId()) > 0;
        if (fault) {
            int updated = reservationMapper.update(null, new UpdateWrapper<Reservation>()
                    .eq("id", reservationId).eq("status", "PENDING").set("status", "REVIEW"));
            if (updated > 0) {
                try {
                    reviewMapper.insertOpen(reservationId, "LOCK_FAULT");
                } catch (DuplicateKeyException ignored) {
                    // 已有未关闭复核
                }
                revokePendingRequests(reservationId, now);
                log.info("未到场判定因门锁状态不确定转人工核实: reservationId={}", reservationId);
            }
            return;
        }
        int updated = reservationMapper.update(null, new UpdateWrapper<Reservation>()
                .eq("id", reservationId).eq("status", "PENDING").set("status", "NO_SHOW"));
        if (updated == 0) {
            return;
        }
        revokePendingRequests(reservationId, now);
        try {
            violationMapper.insert(reservationId, reservation.getUserId(), "NO_SHOW", now);
        } catch (DuplicateKeyException ignored) {
            // 违约记录已存在（幂等）
        }
        log.info("未到场判定完成: reservationId={}", reservationId);
    }

    private void handleExpiry(Long reservationId, LocalDateTime now) {
        Reservation snapshot = reservationMapper.selectById(reservationId);
        if (snapshot == null) {
            return;
        }
        roomMapper.selectByIdForUpdate(snapshot.getRoomId());
        userMapper.selectByIdForUpdate(snapshot.getUserId());
        Reservation reservation = reservationMapper.selectByIdForUpdate(reservationId);
        if (reservation == null || !"IN_USE".equals(reservation.getStatus())
                || reservation.getOccupancyEndAt().isAfter(now)) {
            return;
        }
        reservationMapper.update(null, new UpdateWrapper<Reservation>()
                .eq("id", reservationId).eq("status", "IN_USE")
                .set("status", "COMPLETED")
                .set("actual_end_at", reservation.getOccupancyEndAt()));
        revokePendingRequests(reservationId, now);
    }

    private void revokePendingRequests(Long reservationId, LocalDateTime now) {
        accessRequestMapper.update(null, new UpdateWrapper<AccessRequest>()
                .eq("reservation_id", reservationId).eq("status", "PENDING")
                .set("status", "REVOKED").set("completed_at", now));
    }
}
