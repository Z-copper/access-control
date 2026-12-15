package com.campus.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 管理员撤销违约。 */
@Data
public class ViolationRevokeDto {

    @NotBlank(message = "reason 不能为空")
    @Size(max = 500, message = "reason 不能超过 500 个字符")
    private String reason;
}
