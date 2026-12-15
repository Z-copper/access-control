package com.campus.space.controller;

import com.campus.space.common.PageData;
import com.campus.space.common.Result;
import com.campus.space.dto.PageQueryDto;
import com.campus.space.service.NotificationService;
import com.campus.space.vo.NotificationReadVo;
import com.campus.space.vo.NotificationVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 本人站内通知（密码重置通知等，正文不含密码）。 */
@RestController
@RequestMapping("/api/notifications")
@Tag(name = "通知", description = "本人站内通知")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    @Operation(summary = "本人通知分页查询")
    public Result<PageData<NotificationVo>> list(@Valid PageQueryDto query) {
        return Result.ok(notificationService.list(query));
    }

    @PutMapping("/{id}/read")
    @Operation(summary = "标记通知已读", description = "仅本人；重复设置保持原 readAt；需 Idempotency-Key")
    public Result<NotificationReadVo> read(@PathVariable Long id,
                                           @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return Result.ok(notificationService.markRead(id, idempotencyKey));
    }
}
