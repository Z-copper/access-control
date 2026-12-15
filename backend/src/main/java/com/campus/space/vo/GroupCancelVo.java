package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.AllArgsConstructor;
import lombok.Data;

/** 团体申请撤回/取消结果。 */
@Data
@AllArgsConstructor
public class GroupCancelVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String status;
}
