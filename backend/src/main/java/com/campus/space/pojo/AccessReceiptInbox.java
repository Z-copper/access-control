package com.campus.space.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 回执受理收件箱（access_receipt_inbox）：先落库受理时刻，再处理。 */
@Data
@TableName("access_receipt_inbox")
public class AccessReceiptInbox {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long accessRequestId;
    private Long epochId;
    private LocalDateTime admittedAt;
    private String result;
    private String processingStatus;
    private String rejectionReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
