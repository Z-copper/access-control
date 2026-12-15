package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

/** 管理员楼栋范围。 */
@Data
@AllArgsConstructor
public class UserBuildingsVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;
    private List<String> buildingIds;
}
