package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

/** 取消结果。 */
@Data
@AllArgsConstructor
public class CancelResultVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long reservationId;
    private String status;
    private LocalDateTime cancelledAt;
}
