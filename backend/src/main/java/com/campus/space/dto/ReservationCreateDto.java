package com.campus.space.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

/** 创建自习间预约。 */
@Data
public class ReservationCreateDto {

    @NotNull(message = "roomId 不能为空")
    private Long roomId;

    @NotNull(message = "startAt 不能为空")
    private LocalDateTime startAt;

    @NotNull(message = "endAt 不能为空")
    private LocalDateTime endAt;
}
