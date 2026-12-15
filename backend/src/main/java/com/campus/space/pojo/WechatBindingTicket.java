package com.campus.space.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 微信绑定票据（wechat_binding_ticket）：只存票据摘要，短期一次性使用。 */
@Data
@TableName("wechat_binding_ticket")
public class WechatBindingTicket {

    @TableId(type = IdType.AUTO)
    private Long id;
    private byte[] ticketHash;
    private String appId;
    private String openId;
    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
    private LocalDateTime consumedAt;
    private Long consumedBy;
}
