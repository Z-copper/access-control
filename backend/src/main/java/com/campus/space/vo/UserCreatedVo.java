package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.AllArgsConstructor;
import lombok.Data;

/** 创建用户后的返回。 */
@Data
@AllArgsConstructor
public class UserCreatedVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String status;
}
