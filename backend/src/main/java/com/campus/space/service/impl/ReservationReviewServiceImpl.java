package com.campus.space.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import com.campus.space.common.PageData;
import com.campus.space.dto.ReservationReviewResolveDto;
import com.campus.space.dto.ReviewQueryDto;
import com.campus.space.mapper.AccessRequestMapper;
import com.campus.space.mapper.AdminBuildingMapper;
import com.campus.space.mapper.ReservationMapper;
import com.campus.space.mapper.ReservationReviewMapper;
import com.campus.space.mapper.RoomMapper;
import com.campus.space.mapper.SysUserMapper;
import com.campus.space.mapper.ViolationRecordMapper;
import com.campus.space.pojo.AccessRequest;
import com.campus.space.pojo.ApiIdempotency;
import com.campus.space.pojo.Reservation;
import com.campus.space.pojo.ReservationReview;
import com.campus.space.pojo.Room;
import com.campus.space.security.CurrentUser;
import com.campus.space.security.LoginUser;
import com.campus.space.service.AccessScopeService;
import com.campus.space.service.IdempotencyService;
import com.campus.space.service.ReservationReviewService;
import com.campus.space.vo.ReviewResolveVo;
import com.campus.space.vo.ReviewVo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** 预约复核实现：核实结果只作用于 REVIEW 状态，已取消/已完成/未到场的预约不会被恢复密码。 */
@Service
public class ReservationReviewServiceImpl implements ReservationReviewService {

    private static final Logger log = LoggerFactory.getLogger(ReservationReviewServiceImpl.class);

    private final ReservationReviewMapper reviewMapper;
    private final ReservationMapper reservationMapper;
    private final RoomMapper roomMapper;
    private final SysUserMapper userMapper;
    private final AdminBuildingMapper adminBuildingMapper;
    private final ViolationRecordMapper violationMapper;
    private final AccessRequestMapper accessRequestMapper;
    private final IdempotencyService idempotencyService;
    private final AccessScopeService scope;

    public ReservationReviewServiceImpl(ReservationReviewMapper reviewMapper, ReservationMapper reservationMapper,
                                        RoomMapper roomMapper, SysUserMapper userMapper,
                                        AdminBuildingMapper adminBuildingMapper, ViolationRecordMapper violationMapper,
                                        AccessRequestMapper accessRequestMapper,
                                        IdempotencyService idempotencyService, AccessScopeService scope) {
        this.reviewMapper = reviewMapper;
        this.reservationMapper = reservationMapper;
        this.roomMapper = roomMapper;
        this.userMapper = userMapper;
        this.adminBuildingMapper = adminBuildingMapper;
        this.violationMapper = violationMapper;
        this.accessRequestMapper = accessRequestMapper;
        this.idempotencyService = idempotencyService;
        this.scope = scope;
    }

    @Override
    public PageData<ReviewVo> list(ReviewQueryDto query) {
        LoginUser current = CurrentUser.get();
        QueryWrapper<ReservationReview> wrapper = new QueryWrapper<>();
        if (!current.hasRole("SYSTEM_ADMIN")) {
            List<Long> buildings = adminBuildingMapper.selectBuildingIds(current.getUserId());
            if (buildings.isEmpty()) {
                return new PageData<>(0, List.of());
            }
            List<Long> roomIds = roomMapper.selectList(new QueryWrapper<Room>().select("id")
                    .in("building_id", buildings)).stream().map(Room::getId).toList();
            if (roomIds.isEmpty()) {
                return new PageData<>(0, List.of());
            }
            String placeholders = roomIds.stream().map(String::valueOf).collect(Collectors.joining(","));
            wrapper.inSql("reservation_id", "SELECT id FROM reservation WHERE room_id IN (" + placeholders + ")");
        }
        if (query.getStatus() != null && !query.getStatus().isBlank()) {
            wrapper.eq("status", query.getStatus());
        }
        wrapper.orderByDesc("opened_at").orderByDesc("id");
        Page<ReservationReview> page = reviewMapper.selectPage(
                new Page<>(query.getPage(), query.getPageSize()), wrapper);
        return new PageData<>(page.getTotal(), toVoList(page.getRecords()));
    }

    @Override
    @Transactional
    public ReviewResolveVo resolve(Long reviewId, ReservationReviewResolveDto dto, String idempotencyKey) {
        LoginUser current = CurrentUser.get();
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("id", reviewId);
        payload.put("body", dto);
        ApiIdempotency existing = idempotencyService.begin("reservation.review.resolve", idempotencyKey, payload);
        if (existing != null) {
            return replay(existing, reviewId);
        }
        ReservationReview review = reviewMapper.selectById(reviewId);
        if (review == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "复核记录不存在");
        }
        Reservation reservationSnapshot = reservationMapper.selectById(review.getReservationId());
        if (reservationSnapshot == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "复核对应的预约不存在");
        }
        Room room = roomMapper.selectById(reservationSnapshot.getRoomId());
        if (room == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "复核对应的房间不存在");
        }
        scope.requireRoomManageable(current, room);
        // 统一锁顺序：房间 → 用户 → 预约 → 复核
        roomMapper.selectByIdForUpdate(room.getId());
        userMapper.selectByIdForUpdate(reservationSnapshot.getUserId());
        Reservation reservation = reservationMapper.selectByIdForUpdate(reservationSnapshot.getId());
        ReservationReview locked = reviewMapper.selectByIdForUpdate(reviewId);
        if (locked == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "复核记录不存在");
        }
        LocalDateTime now = LocalDateTime.now();
        if ("OPEN".equals(locked.getStatus())) {
            String code = dto.getResolutionCode();
            if ("CHECKIN_CONFIRMED".equals(code)) {
                if ("REVIEW".equals(reservation.getStatus())) {
                    reservationMapper.update(null, new UpdateWrapper<Reservation>()
                            .eq("id", reservation.getId()).eq("status", "REVIEW")
                            .set("status", "IN_USE")
                            .set("first_opened_at", now));
                    reservation.setStatus("IN_USE");
                }
            } else if ("NO_SHOW".equals(code)) {
                if ("REVIEW".equals(reservation.getStatus())) {
                    reservationMapper.update(null, new UpdateWrapper<Reservation>()
                            .eq("id", reservation.getId()).eq("status", "REVIEW")
                            .set("status", "NO_SHOW"));
                    reservation.setStatus("NO_SHOW");
                }
                if ("NO_SHOW".equals(reservation.getStatus())) {
                    try {
                        violationMapper.insert(reservation.getId(), reservation.getUserId(), "NO_SHOW", now);
                    } catch (DuplicateKeyException ignored) {
                        // 违约记录已存在
                    }
                }
            } else if ("EXEMPT".equals(code)) {
                if ("REVIEW".equals(reservation.getStatus())) {
                    reservationMapper.update(null, new UpdateWrapper<Reservation>()
                            .eq("id", reservation.getId()).eq("status", "REVIEW")
                            .set("status", "CANCELLED")
                            .set("cancelled_at", now)
                            .set("cancelled_by", current.getUserId())
                            .set("cancellation_reason", "复核免责：" + dto.getResolutionNote().trim())
                            .setSql("password_version = password_version + 1"));
                    reservation.setStatus("CANCELLED");
                    accessRequestMapper.update(null, new UpdateWrapper<AccessRequest>()
                            .eq("reservation_id", reservation.getId()).eq("status", "PENDING")
                            .set("status", "REVOKED").set("completed_at", now));
                }
            } else {
                throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                        "resolutionCode 只能为 CHECKIN_CONFIRMED、NO_SHOW 或 EXEMPT");
            }
            reviewMapper.update(null, new UpdateWrapper<ReservationReview>()
                    .eq("id", reviewId).eq("status", "OPEN")
                    .set("status", "RESOLVED")
                    .set("resolved_by", current.getUserId())
                    .set("resolved_at", now)
                    .set("resolution_code", code)
                    .set("resolution_note", dto.getResolutionNote().trim()));
        }
        idempotencyService.complete(current, "reservation.review.resolve", idempotencyKey,
                "RESERVATION_REVIEW", String.valueOf(reviewId));
        log.info("处理预约复核: reviewId={}, code={}, operator={}, reservationStatus={}",
                reviewId, dto.getResolutionCode(), current.getUserId(), reservation.getStatus());
        return new ReviewResolveVo(reviewId, "RESOLVED", reservation.getStatus());
    }

    private ReviewResolveVo replay(ApiIdempotency existing, Long reviewId) {
        if (!"RESERVATION_REVIEW".equals(existing.getResultType())
                || !String.valueOf(reviewId).equals(existing.getResultId())) {
            throw new BusinessException(ErrorCode.CONFLICT, "幂等记录与当前请求不匹配，请更换 Idempotency-Key");
        }
        ReservationReview review = reviewMapper.selectById(reviewId);
        if (review == null) {
            throw new BusinessException(ErrorCode.CONFLICT, "幂等记录对应的复核不存在");
        }
        Reservation reservation = reservationMapper.selectById(review.getReservationId());
        return new ReviewResolveVo(review.getId(), review.getStatus(),
                reservation == null ? null : reservation.getStatus());
    }

    private List<ReviewVo> toVoList(List<ReservationReview> reviews) {
        if (reviews.isEmpty()) {
            return List.of();
        }
        Set<Long> reservationIds = reviews.stream().map(ReservationReview::getReservationId).collect(Collectors.toSet());
        Map<Long, Reservation> reservationMap = new HashMap<>();
        reservationMapper.selectBatchIds(reservationIds).forEach(item -> reservationMap.put(item.getId(), item));
        Set<Long> roomIds = reservationMap.values().stream().map(Reservation::getRoomId).collect(Collectors.toSet());
        Map<Long, String> roomNames = new HashMap<>();
        roomMapper.selectBatchIds(roomIds).forEach(room -> roomNames.put(room.getId(), room.getRoomName()));
        List<ReviewVo> result = new ArrayList<>(reviews.size());
        for (ReservationReview review : reviews) {
            Reservation reservation = reservationMap.get(review.getReservationId());
            ReviewVo vo = new ReviewVo();
            vo.setReviewId(review.getId());
            vo.setReservationId(review.getReservationId());
            vo.setRoomId(reservation == null ? null : reservation.getRoomId());
            vo.setRoomName(reservation == null ? null : roomNames.get(reservation.getRoomId()));
            vo.setReasonCode(review.getReasonCode());
            vo.setStatus(review.getStatus());
            vo.setOpenedAt(review.getOpenedAt());
            vo.setResolutionCode(review.getResolutionCode());
            vo.setResolutionNote(review.getResolutionNote());
            vo.setResolvedAt(review.getResolvedAt());
            result.add(vo);
        }
        return result;
    }
}
