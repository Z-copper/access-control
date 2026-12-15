package com.campus.space.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 设备验证与回执关联请求（access_request）。 */
@Data
@TableName("access_request")
public class AccessRequest {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long deviceId;
    private Long roomId;
    private String externalRequestId;
    private Long reservationId;
    private LocalDateTime verificationAt;
    private LocalDateTime expiresAt;
    private LocalDateTime receiptReceivedAt;
    private LocalDateTime completedAt;
    private String status;
    private String denialReason;
    private byte[] requestFingerprint;
    private Integer fingerprintKeyVersion;
}
