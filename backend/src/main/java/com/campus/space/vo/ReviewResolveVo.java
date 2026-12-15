package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.AllArgsConstructor;
import lombok.Data;

/** 复核处理结果。 */
@Data
@AllArgsConstructor
public class ReviewResolveVo {

    @JsonSerialize(using = ToStringSerializer.class)
    private Long reviewId;
    private String status;
    private String reservationStatus;
}
