package com.campus.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 管理员处理预约复核。 */
@Data
public class ReservationReviewResolveDto {

    @NotBlank(message = "resolutionCode 不能为空")
    @Pattern(regexp = "CHECKIN_CONFIRMED|NO_SHOW|EXEMPT",
            message = "resolutionCode 只能为 CHECKIN_CONFIRMED、NO_SHOW 或 EXEMPT")
    private String resolutionCode;

    @NotBlank(message = "resolutionNote 不能为空")
    @Size(max = 500, message = "resolutionNote 不能超过 500 个字符")
    private String resolutionNote;
}
