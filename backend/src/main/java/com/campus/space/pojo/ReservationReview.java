package com.campus.space.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 预约人工复核（reservation_review）。 */
@Data
@TableName("reservation_review")
public class ReservationReview {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reservationId;
    private String reasonCode;
    private String status;
    private LocalDateTime openedAt;
    private Long resolvedBy;
    private LocalDateTime resolvedAt;
    private String resolutionCode;
    private String resolutionNote;
}
