package com.campus.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 管理员取消预约（必须填写原因）。 */
@Data
public class AdminCancelDto {

    @NotBlank(message = "reason 不能为空")
    @Size(max = 500, message = "reason 不能超过 500 个字符")
    private String reason;
}
