package com.campus.space.controller;

import com.campus.space.common.Result;
import com.campus.space.dto.AdminCancelDto;
import com.campus.space.dto.PasswordResetDto;
import com.campus.space.service.ReservationService;
import com.campus.space.vo.CancelResultVo;
import com.campus.space.vo.PasswordResetResultVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 管理员处理预约：取消与密码重置（仅所辖楼栋；必须填写原因；需要 Idempotency-Key）。 */
@RestController
@RequestMapping("/api/admin/reservations")
@PreAuthorize("hasAnyRole('ROOM_ADMIN', 'SYSTEM_ADMIN')")
@Tag(name = "预约管理", description = "管理员取消预约与重置密码")
public class AdminReservationController {

    private final ReservationService reservationService;

    public AdminReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "管理员取消预约", description = "用于学生超过取消截止时间的特殊情形，留痕")
    public Result<CancelResultVo> cancel(@PathVariable Long id,
                                         @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                                         @Valid @RequestBody AdminCancelDto dto) {
        return Result.ok(reservationService.adminCancel(id, dto, idempotencyKey));
    }

    @PostMapping("/{id}/password/reset")
    @Operation(summary = "重置预约密码", description = "新密码与旧密码不同，并发送不含密码的站内通知")
    public Result<PasswordResetResultVo> resetPassword(@PathVariable Long id,
                                                       @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                                                       @Valid @RequestBody PasswordResetDto dto) {
        return Result.ok(reservationService.resetPassword(id, dto, idempotencyKey));
    }
}
