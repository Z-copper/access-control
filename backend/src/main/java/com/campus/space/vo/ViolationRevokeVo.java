package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

/** 违约撤销结果。 */
@Data
@AllArgsConstructor
public class ViolationRevokeVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long violationId;
    private String status;
    private LocalDateTime handledAt;
}
