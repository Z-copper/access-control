package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;

/** 开放例外展示对象。 */
@Data
public class ExceptionVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private String type;
    private String status;
    private String reason;
    private LocalDateTime createdAt;
    private LocalDateTime revokedAt;
    private String revokeReason;
}
