package com.campus.space.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/** 确认 AI 草稿：按房间类型复用原个人预约或团体申请接口。 */
@Data
public class AiReservationDraftConfirmDto {

    @NotNull(message = "roomId 不能为空")
    private Long roomId;

    @NotNull(message = "startAt 不能为空")
    private LocalDateTime startAt;

    @NotNull(message = "endAt 不能为空")
    private LocalDateTime endAt;

    @Size(max = 100, message = "groupName 不能超过 100 个字符")
    private String groupName;

    @Size(max = 120, message = "eventName 不能超过 120 个字符")
    private String eventName;

    @Min(value = 1, message = "expectedPeople 至少为 1")
    @Max(value = 5000, message = "expectedPeople 过大")
    private Integer expectedPeople;
}
