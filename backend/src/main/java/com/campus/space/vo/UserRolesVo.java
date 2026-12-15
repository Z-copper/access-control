package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

/** 用户角色替换结果。 */
@Data
@AllArgsConstructor
public class UserRolesVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private List<String> roleCodes;
}
