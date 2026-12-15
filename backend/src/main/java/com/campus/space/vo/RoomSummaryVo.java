package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;

/** 房间展示对象（不含门锁凭证）。 */
@Data
public class RoomSummaryVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long buildingId;
    private String buildingName;
    private String roomType;
    private String roomCode;
    private String roomName;
    private Integer capacity;
    private String status;
}
