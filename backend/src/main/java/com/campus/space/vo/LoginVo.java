package com.campus.space.vo;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/** 登录结果。 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LoginVo {

    private String token;
    private LocalDateTime expiresAt;
    private UserBrief user;

    /** 登录返回的用户摘要。 */
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UserBrief {
        @JsonSerialize(using = ToStringSerializer.class)
        private Long id;
        private String displayName;
        private List<String> roles;
    }
}
