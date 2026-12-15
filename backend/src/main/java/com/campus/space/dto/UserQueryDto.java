package com.campus.space.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 用户分页查询参数。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class UserQueryDto extends PageQueryDto {

    @Size(max = 64, message = "username 不能超过 64 个字符")
    private String username;
}
