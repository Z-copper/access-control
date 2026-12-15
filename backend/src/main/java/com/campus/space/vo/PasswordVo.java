package com.campus.space.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

/** 本人查看的开门密码（不落库、不写日志）。 */
@Data
@AllArgsConstructor
public class PasswordVo {

    private String password;
    private LocalDateTime validFrom;
    private LocalDateTime validUntil;
}
