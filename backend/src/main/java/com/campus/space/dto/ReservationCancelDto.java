package com.campus.space.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

/** 本人取消预约（原因可选）。 */
@Data
public class ReservationCancelDto {

    @Size(max = 500, message = "reason 不能超过 500 个字符")
    private String reason;
}
