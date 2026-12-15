package com.campus.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 新建门锁（初始不绑定房间、不带凭证）。 */
@Data
public class LockCreateDto {

    @NotBlank(message = "deviceCode 不能为空")
    @Size(max = 64, message = "deviceCode 不能超过 64 个字符")
    private String deviceCode;

    @Pattern(regexp = "NORMAL|FAULT|OFFLINE|DISABLED", message = "status 取值不合法")
    private String status;
}
