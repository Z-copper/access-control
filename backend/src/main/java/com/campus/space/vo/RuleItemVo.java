package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalTime;

/** 开放规则项。 */
@Data
public class RuleItemVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private Integer weekday;
    private LocalTime startTime;
    private LocalTime endTime;
    private String status;
}
