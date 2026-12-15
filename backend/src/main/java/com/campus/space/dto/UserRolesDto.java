package com.campus.space.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.List;

/** 按完整列表替换用户角色。 */
@Data
public class UserRolesDto {

    @NotNull(message = "roleCodes 不能为空")
    private List<String> roleCodes;
}
