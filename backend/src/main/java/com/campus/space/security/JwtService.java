package com.campus.space.security;

import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import com.campus.space.config.CampusProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * JWT 签发与校验（HS256）。密钥来自 JWT_SECRET 环境变量，不写入源码或日志；
 * 长度不足 32 字节时先做 SHA-256 再作为 HMAC 密钥。
 */
@Service
public class JwtService {

    private static final ZoneId BEIJING = ZoneId.of("Asia/Shanghai");
    private final SecretKey key;
    private final int ttlMinutes;

    public JwtService(CampusProperties properties) {
        String secret = properties.getJwt().getSecret();
        this.ttlMinutes = Math.max(1, properties.getJwt().getTtlMinutes());
        this.key = (secret == null || secret.isBlank()) ? null : buildKey(secret);
    }

    private SecretKey buildKey(String secret) {
        byte[] material = secret.getBytes(StandardCharsets.UTF_8);
        if (material.length >= 32) {
            return Keys.hmacShaKeyFor(material);
        }
        try {
            return Keys.hmacShaKeyFor(MessageDigest.getInstance("SHA-256").digest(material));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public IssuedToken issue(Long userId, String username, List<String> roles, long tokenVersion) {
        if (key == null) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED, "登录功能未启用：JWT_SECRET 未配置");
        }
        Instant now = Instant.now();
        Instant expires = now.plus(ttlMinutes, ChronoUnit.MINUTES);
        String jti = UUID.randomUUID().toString().replace("-", "");
        String token = Jwts.builder()
                .subject(String.valueOf(userId))
                .id(jti)
                .claim("username", username)
                .claim("roles", roles)
                .claim("tv", tokenVersion)
                .issuedAt(Date.from(now))
                .expiration(Date.from(expires))
                .signWith(key)
                .compact();
        LocalDateTime expiresAt = LocalDateTime.ofInstant(expires, BEIJING);
        return new IssuedToken(token, jti, expiresAt);
    }

    public Claims parse(String token) {
        if (key == null) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED, "登录功能未启用：JWT_SECRET 未配置");
        }
        try {
            return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
        } catch (JwtException | IllegalArgumentException ex) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED, "登录已失效，请重新登录");
        }
    }

    public int getTtlMinutes() {
        return ttlMinutes;
    }

    /** 签发结果：令牌、jti 与过期时间。 */
    public record IssuedToken(String token, String jti, LocalDateTime expiresAt) {
    }
}
