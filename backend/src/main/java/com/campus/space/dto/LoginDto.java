package com.campus.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 登录参数。 */
@Data
public class LoginDto {

    @NotBlank(message = "username 不能为空")
    @Size(max = 64, message = "username 不能超过 64 个字符")
    private String username;

    @NotBlank(message = "password 不能为空")
    @Size(max = 128, message = "password 不能超过 128 个字符")
    private String password;
}
