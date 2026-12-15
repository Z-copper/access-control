package com.campus.space.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 门锁事件审计（access_event），不保存密码。 */
@Data
@TableName("access_event")
public class AccessEvent {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long accessRequestId;
    private String eventType;
    private String outcome;
    private String reasonCode;
    private LocalDateTime occurredAt;
    private String idempotencyKey;
}
