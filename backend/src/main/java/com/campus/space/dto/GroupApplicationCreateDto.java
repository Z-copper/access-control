package com.campus.space.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/** 创建/修改活动室团体申请。 */
@Data
public class GroupApplicationCreateDto {

    @NotNull(message = "roomId 不能为空")
    private Long roomId;

    @NotBlank(message = "groupName 不能为空")
    @Size(max = 100, message = "groupName 不能超过 100 个字符")
    private String groupName;

    @NotBlank(message = "eventName 不能为空")
    @Size(max = 120, message = "eventName 不能超过 120 个字符")
    private String eventName;

    @NotNull(message = "expectedPeople 不能为空")
    @Min(value = 1, message = "expectedPeople 至少为 1")
    @Max(value = 5000, message = "expectedPeople 过大")
    private Integer expectedPeople;

    @NotNull(message = "startAt 不能为空")
    private LocalDateTime startAt;

    @NotNull(message = "endAt 不能为空")
    private LocalDateTime endAt;
}
