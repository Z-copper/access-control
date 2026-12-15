package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;

/** 预约展示对象（列表与详情不含密码）。 */
@Data
public class ReservationVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long roomId;
    private String roomName;
    private String roomType;
    private LocalDateTime startAt;
    private LocalDateTime plannedEndAt;
    private LocalDateTime occupancyEndAt;
    private LocalDateTime actualEndAt;
    private String status;
    private LocalDateTime cancelDeadlineAt;
}
