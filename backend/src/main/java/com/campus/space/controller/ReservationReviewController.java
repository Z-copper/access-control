package com.campus.space.controller;

import com.campus.space.common.PageData;
import com.campus.space.common.Result;
import com.campus.space.dto.ReservationReviewResolveDto;
import com.campus.space.dto.ReviewQueryDto;
import com.campus.space.service.ReservationReviewService;
import com.campus.space.vo.ReviewResolveVo;
import com.campus.space.vo.ReviewVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 预约复核：辖区管理员查询与人工处理（系统/数据库故障或门锁故障导致的待核实）。 */
@RestController
@RequestMapping("/api/admin/reservation-reviews")
@PreAuthorize("hasAnyRole('ROOM_ADMIN', 'SYSTEM_ADMIN')")
@Tag(name = "预约复核", description = "人工核实待处理预约")
public class ReservationReviewController {

    private final ReservationReviewService reviewService;

    public ReservationReviewController(ReservationReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping
    @Operation(summary = "复核分页查询", description = "房间管理员仅所辖楼栋，系统管理员全部")
    public Result<PageData<ReviewVo>> list(@Valid ReviewQueryDto query) {
        return Result.ok(reviewService.list(query));
    }

    @PostMapping("/{id}/resolve")
    @Operation(summary = "处理复核", description = "CHECKIN_CONFIRMED/NO_SHOW/EXEMPT；不恢复已取消或结束的密码；需 Idempotency-Key")
    public Result<ReviewResolveVo> resolve(@PathVariable Long id,
                                           @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                                           @Valid @RequestBody ReservationReviewResolveDto dto) {
        return Result.ok(reviewService.resolve(id, dto, idempotencyKey));
    }
}
