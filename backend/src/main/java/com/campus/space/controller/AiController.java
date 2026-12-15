package com.campus.space.controller;

import com.campus.space.common.Result;
import com.campus.space.dto.AiChatDto;
import com.campus.space.dto.AiReservationDraftConfirmDto;
import com.campus.space.dto.AiReservationDraftCreateDto;
import com.campus.space.service.AiService;
import com.campus.space.vo.AiAnswerVo;
import com.campus.space.vo.AiConfirmVo;
import com.campus.space.vo.AiDraftVo;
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

/** DeepSeek AI 助手：只读咨询与预约草稿（不直接写预约/申请，不暴露密码与凭证）。 */
@RestController
@RequestMapping("/api/ai")
@PreAuthorize("hasRole('STUDENT')")
@Tag(name = "AI 助手", description = "只读咨询、预约草稿与确认")
public class AiController {

    private final AiService aiService;

    public AiController(AiService aiService) {
        this.aiService = aiService;
    }

    @PostMapping("/chat")
    @Operation(summary = "AI 只读咨询", description = "仅查询当前登录学生本人的数据或公开规则；模型不可用时降级返回系统查询结果")
    public Result<AiAnswerVo> chat(@Valid @RequestBody AiChatDto dto) {
        return Result.ok(aiService.chat(dto));
    }

    @PostMapping("/reservation-drafts")
    @Operation(summary = "创建 AI 预约草稿", description = "字段不齐返回 NEEDS_INFO 且不建草稿；齐备并通过校验后创建 10 分钟有效的 PENDING 草稿（不占房）；需 Idempotency-Key")
    public Result<AiDraftVo> createDraft(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody AiReservationDraftCreateDto dto) {
        return Result.ok(aiService.createDraft(dto, idempotencyKey));
    }

    @PostMapping("/reservation-drafts/{id}/confirm")
    @Operation(summary = "确认 AI 预约草稿", description = "按房间类型调用原个人预约或团体申请接口；重复确认返回同一结果；需 Idempotency-Key")
    public Result<AiConfirmVo> confirm(
            @PathVariable Long id,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody AiReservationDraftConfirmDto dto) {
        return Result.ok(aiService.confirmDraft(id, dto, idempotencyKey));
    }
}
