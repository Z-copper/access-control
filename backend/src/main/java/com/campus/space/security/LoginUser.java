package com.campus.space.security;

import java.time.LocalDateTime;
import java.util.List;

/** 登录上下文中的当前用户（来自有效令牌 + 数据库实时状态）。 */
public class LoginUser {

    private final Long userId;
    private final String username;
    private final String displayName;
    private final List<String> roles;
    private final String jti;
    private final long tokenVersion;
    private final LocalDateTime tokenExpiresAt;

    public LoginUser(Long userId, String username, String displayName, List<String> roles,
                     String jti, long tokenVersion, LocalDateTime tokenExpiresAt) {
        this.userId = userId;
        this.username = username;
        this.displayName = displayName;
        this.roles = roles == null ? List.of() : List.copyOf(roles);
        this.jti = jti;
        this.tokenVersion = tokenVersion;
        this.tokenExpiresAt = tokenExpiresAt;
    }

    public Long getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public List<String> getRoles() {
        return roles;
    }

    public String getJti() {
        return jti;
    }

    public long getTokenVersion() {
        return tokenVersion;
    }

    public LocalDateTime getTokenExpiresAt() {
        return tokenExpiresAt;
    }

    public boolean hasRole(String role) {
        return roles.contains(role);
    }
}
