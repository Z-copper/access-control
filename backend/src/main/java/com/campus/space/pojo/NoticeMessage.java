package com.campus.space.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 站内通知（notice_message），正文不含密码。 */
@Data
@TableName("notice_message")
public class NoticeMessage {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long recipientId;
    private String idempotencyKey;
    private String messageType;
    private Long reservationId;
    private String messageText;
    private LocalDateTime readAt;
    private LocalDateTime createdAt;
}
