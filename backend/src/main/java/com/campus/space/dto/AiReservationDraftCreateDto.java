package com.campus.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/** 创建 AI 预约草稿（模型只解析，不直接写预约）。 */
@Data
public class AiReservationDraftCreateDto {

    @NotBlank(message = "message 不能为空")
    @Size(max = 2000, message = "message 不能超过 2000 个字符")
    private String message;

    @Pattern(regexp = "STUDY|ACTIVITY", message = "roomType 只能为 STUDY 或 ACTIVITY")
    private String roomType;

    private LocalDateTime desiredStartAt;

    private LocalDateTime desiredEndAt;
}
