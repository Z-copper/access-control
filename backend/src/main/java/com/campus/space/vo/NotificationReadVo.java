package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

/** 通知已读结果。 */
@Data
@AllArgsConstructor
public class NotificationReadVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private LocalDateTime readAt;
}
