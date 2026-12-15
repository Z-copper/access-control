package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

import java.time.LocalDateTime;

/** 活动室申请展示对象。 */
@Data
public class GroupApplicationVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long roomId;
    private String roomName;
    private String applicantName;
    private String groupName;
    private String eventName;
    private Integer expectedPeople;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private String status;
    private String reviewComment;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long reservationId;
    private LocalDateTime createdAt;
}
