package com.campus.space.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 业务请求幂等记录（api_idempotency），不保存敏感响应。 */
@Data
@TableName("api_idempotency")
public class ApiIdempotency {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String actorType;
    private String actorId;
    private String operation;
    private String idempotencyKey;
    private byte[] requestFingerprint;
    private Integer fingerprintKeyVersion;
    private String state;
    private String resultType;
    private String resultId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime retainUntil;
}
