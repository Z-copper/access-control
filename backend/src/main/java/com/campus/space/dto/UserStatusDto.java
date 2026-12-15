package com.campus.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

/** 启用或停用用户。 */
@Data
public class UserStatusDto {

    @NotBlank(message = "status 不能为空")
    @Pattern(regexp = "ENABLED|DISABLED", message = "status 只能为 ENABLED 或 DISABLED")
    private String status;
}
