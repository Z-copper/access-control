package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;

/** 本人违约记录展示对象。 */
@Data
public class ViolationVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long reservationId;
    private String type;
    private String status;
    private LocalDateTime occurredAt;
    private LocalDateTime handledAt;
    private String handlingReason;
}
