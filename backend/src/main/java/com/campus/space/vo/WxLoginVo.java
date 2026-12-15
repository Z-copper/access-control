package com.campus.space.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

/** 微信登录结果：已绑定返回令牌；未绑定返回绑定票据（短期一次性）。 */
@Data
@AllArgsConstructor
public class WxLoginVo {

    private String token;
    private LocalDateTime expiresAt;
    private boolean bindingRequired;
    private String bindingTicket;
    private LocalDateTime bindingTicketExpiresAt;
}
