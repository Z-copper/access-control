package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;

/** 本人站内通知。 */
@Data
public class NotificationVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String messageType;
    private String messageText;
    private LocalDateTime readAt;
    private LocalDateTime createdAt;
}
