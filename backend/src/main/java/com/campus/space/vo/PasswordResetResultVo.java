package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

/** 密码重置结果（不返回新密码）。 */
@Data
@AllArgsConstructor
public class PasswordResetResultVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long reservationId;
    private Integer passwordVersion;
    private LocalDateTime updatedAt;
}
