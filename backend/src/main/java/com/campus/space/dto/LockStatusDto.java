package com.campus.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 修改门锁状态（必须记录原因）。 */
@Data
public class LockStatusDto {

    @NotBlank(message = "status 不能为空")
    @Pattern(regexp = "NORMAL|FAULT|OFFLINE|DISABLED", message = "status 取值不合法")
    private String status;

    @NotBlank(message = "reason 不能为空")
    @Size(max = 500, message = "reason 不能超过 500 个字符")
    private String reason;
}
