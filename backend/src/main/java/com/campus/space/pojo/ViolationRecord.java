package com.campus.space.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 违约记录（violation_record）。 */
@Data
@TableName("violation_record")
public class ViolationRecord {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reservationId;
    private Long userId;
    private String violationType;
    private String status;
    private LocalDateTime occurredAt;
    private Long handledBy;
    private LocalDateTime handledAt;
    private String handlingReason;
}
