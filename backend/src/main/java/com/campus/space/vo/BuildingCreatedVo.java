package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.AllArgsConstructor;
import lombok.Data;

/** 新建楼栋返回。 */
@Data
@AllArgsConstructor
public class BuildingCreatedVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String status;
}
