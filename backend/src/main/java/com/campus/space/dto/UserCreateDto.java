package com.campus.space.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/** 系统管理员创建用户。 */
@Data
public class UserCreateDto {

    @NotBlank(message = "username 不能为空")
    @Size(max = 64, message = "username 不能超过 64 个字符")
    private String username;

    @NotBlank(message = "displayName 不能为空")
    @Size(max = 64, message = "displayName 不能超过 64 个字符")
    private String displayName;

    @NotBlank(message = "initialPassword 不能为空")
    @Size(min = 8, max = 128, message = "initialPassword 长度应为 8—128")
    private String initialPassword;

    @Size(max = 64, message = "studentNumber 不能超过 64 个字符")
    private String studentNumber;

    @NotEmpty(message = "roleCodes 不能为空")
    private List<String> roleCodes;
}
