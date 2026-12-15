package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;

/** 预约复核展示对象。 */
@Data
public class ReviewVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long reviewId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long reservationId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long roomId;
    private String roomName;
    private String reasonCode;
    private String status;
    private LocalDateTime openedAt;
    private String resolutionCode;
    private String resolutionNote;
    private LocalDateTime resolvedAt;
}
