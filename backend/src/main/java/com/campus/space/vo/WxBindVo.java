package com.campus.space.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

/** 微信绑定成功结果。 */
@Data
@AllArgsConstructor
public class WxBindVo {

    private String token;
    private LocalDateTime expiresAt;
}
