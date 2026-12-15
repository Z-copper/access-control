package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

/** 提前结束结果：真实结束时间与释放边界分别返回。 */
@Data
@AllArgsConstructor
public class FinishResultVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long reservationId;
    private String status;
    private LocalDateTime actualEndAt;
    private LocalDateTime occupancyEndAt;
}
