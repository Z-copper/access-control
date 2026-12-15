package com.campus.space.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 预约（reservation）。密码只保存版本与密钥标识，不保存明文。 */
@Data
@TableName("reservation")
public class Reservation {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String reservationCode;
    private Long userId;
    private Long roomId;
    private Long roomTypeId;
    private Long groupApplicationId;
    private LocalDateTime startAt;
    private LocalDateTime plannedEndAt;
    private LocalDateTime occupancyEndAt;
    private LocalDateTime actualEndAt;
    private LocalDateTime firstOpenedAt;
    private LocalDateTime cancelledAt;
    private Long cancelledBy;
    private String cancellationReason;
    private Integer passwordVersion;
    private String passwordKeyId;
    private LocalDateTime cancelDeadlineAt;
    private LocalDateTime passwordValidFrom;
    private LocalDateTime checkinDeadlineAt;
    private Integer receiptTtlSeconds;
    private Integer slotMinutes;
    private String rulesSnapshot;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
