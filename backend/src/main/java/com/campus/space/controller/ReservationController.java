package com.campus.space.controller;

import com.campus.space.common.PageData;
import com.campus.space.common.Result;
import com.campus.space.dto.ReservationCancelDto;
import com.campus.space.dto.ReservationCreateDto;
import com.campus.space.dto.ReservationQueryDto;
import com.campus.space.service.ReservationService;
import com.campus.space.vo.CancelResultVo;
import com.campus.space.vo.FinishResultVo;
import com.campus.space.vo.PasswordVo;
import com.campus.space.vo.ReservationVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 学生本人预约：创建、查询、取消、查看密码与提前结束（仅本人数据）。 */
@RestController
@RequestMapping("/api/reservations")
@Tag(name = "个人预约", description = "自习间预约与本人密码")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @PostMapping
    @Operation(summary = "创建自习间预约", description = "需要 Idempotency-Key；校验日期范围、粒度、时长、休息时间、开放规则、冲突与每日次数")
    public Result<ReservationVo> create(@RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                                        @Valid @RequestBody ReservationCreateDto dto) {
        return Result.ok(reservationService.create(dto, idempotencyKey));
    }

    @GetMapping
    @Operation(summary = "本人预约分页查询")
    public Result<PageData<ReservationVo>> list(@Valid ReservationQueryDto query) {
        return Result.ok(reservationService.list(query));
    }

    @GetMapping("/{id}")
    @Operation(summary = "本人预约详情", description = "列表与详情不含密码")
    public Result<ReservationVo> detail(@PathVariable Long id) {
        return Result.ok(reservationService.detail(id));
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "本人取消预约", description = "取消截止瞬间仍可取消；需要 Idempotency-Key")
    public Result<CancelResultVo> cancel(@PathVariable Long id,
                                         @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                                         @Valid @RequestBody(required = false) ReservationCancelDto dto) {
        return Result.ok(reservationService.cancel(id, dto, idempotencyKey));
    }

    @GetMapping("/{id}/password")
    @Operation(summary = "查看本人预约密码", description = "仅本人且有效状态的预约；响应禁止缓存，不写日志")
    public Result<PasswordVo> password(@PathVariable Long id, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return Result.ok(reservationService.password(id));
    }

    @PostMapping("/{id}/finish")
    @Operation(summary = "提前结束使用", description = "仅使用中本人；真实结束时间与 30 分钟向上取整租放边界分别记录；重复请求不改变结果")
    public Result<FinishResultVo> finish(@PathVariable Long id) {
        return Result.ok(reservationService.finish(id));
    }
}
