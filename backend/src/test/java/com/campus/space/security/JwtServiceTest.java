package com.campus.space.security;

import com.campus.space.common.BusinessException;
import com.campus.space.config.CampusProperties;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** JWT 签发与校验单元测试（不依赖数据库与 Spring 上下文）。 */
class JwtServiceTest {

    private JwtService service(String secret, int ttl) {
        CampusProperties properties = new CampusProperties();
        properties.getJwt().setSecret(secret);
        properties.getJwt().setTtlMinutes(ttl);
        return new JwtService(properties);
    }

    @Test
    @DisplayName("签发的令牌可解析出用户、角色、token_version 与 jti")
    void issueAndParse() {
        JwtService jwt = service("unit-test-secret-please-change-0123456789", 30);
        JwtService.IssuedToken issued = jwt.issue(7L, "tester", List.of("STUDENT"), 3L);

        Claims claims = jwt.parse(issued.token());
        assertThat(claims.getSubject()).isEqualTo("7");
        assertThat(claims.getId()).isEqualTo(issued.jti());
        assertThat(claims.get("username", String.class)).isEqualTo("tester");
        assertThat(claims.get("roles", List.class)).containsExactly("STUDENT");
        assertThat(claims.get("tv", Number.class).longValue()).isEqualTo(3L);
        assertThat(issued.expiresAt()).isAfter(java.time.LocalDateTime.now());
    }

    @Test
    @DisplayName("篡改过的令牌被拒绝")
    void tamperedTokenRejected() {
        JwtService jwt = service("unit-test-secret-please-change-0123456789", 30);
        String token = jwt.issue(7L, "tester", List.of("STUDENT"), 0L).token();
        String tampered = token.substring(0, token.length() - 2) + "xx";

        assertThatThrownBy(() -> jwt.parse(tampered))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("未配置 JWT_SECRET 时给出明确错误而不是启动失败")
    void missingSecretFailsClearly() {
        JwtService jwt = service("", 30);

        assertThatThrownBy(() -> jwt.issue(1L, "u", List.of(), 0L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    @DisplayName("短密钥经 SHA-256 派生后仍可用于 HMAC-SHA256")
    void shortSecretWorks() {
        JwtService jwt = service("short", 30);
        JwtService.IssuedToken issued = jwt.issue(1L, "u", List.of("ROOM_ADMIN"), 0L);
        assertThat(jwt.parse(issued.token()).getSubject()).isEqualTo("1");
    }
}
