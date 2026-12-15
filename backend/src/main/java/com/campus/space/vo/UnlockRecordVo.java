package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;

/** 开锁记录项。 */
@Data
public class UnlockRecordVo {

    private String requestId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long roomId;
    private String eventType;
    private String outcome;
    private LocalDateTime occurredAt;
}
