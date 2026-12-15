package com.campus.space.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

/** 密码验证结果：允许开锁不等于已签到。 */
@Data
@AllArgsConstructor
public class UnlockVerificationVo {

    private String requestId;
    private boolean allowed;
    private LocalDateTime expiresAt;
}
