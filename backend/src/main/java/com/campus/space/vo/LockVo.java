package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;

/** 门锁展示对象（不返回凭证摘要与明文）。 */
@Data
public class LockVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String deviceCode;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long roomId;
    private String roomName;
    private String status;
    private LocalDateTime lockedUntil;
}
