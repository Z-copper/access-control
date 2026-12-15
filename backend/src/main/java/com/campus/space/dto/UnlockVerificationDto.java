package com.campus.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 设备密码验证请求。 */
@Data
public class UnlockVerificationDto {

    @NotBlank(message = "requestId 不能为空")
    @Size(max = 64, message = "requestId 不能超过 64 个字符")
    private String requestId;

    @NotBlank(message = "password 不能为空")
    @Pattern(regexp = "\\d{6}", message = "password 必须是 6 位数字字符串")
    private String password;
}
