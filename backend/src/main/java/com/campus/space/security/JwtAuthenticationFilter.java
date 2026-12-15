package com.campus.space.security;

import com.campus.space.mapper.AuthTokenRevocationMapper;
import com.campus.space.mapper.SysUserMapper;
import com.campus.space.mapper.SysUserRoleMapper;
import com.campus.space.pojo.SysUser;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

/**
 * 解析 Authorization: Bearer 令牌，并结合数据库实时核对：
 * 用户仍启用、token_version 未变化、jti 未被撤销；角色按数据库当前有效角色计算。
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final ZoneId BEIJING = ZoneId.of("Asia/Shanghai");

    private final JwtService jwtService;
    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final AuthTokenRevocationMapper revocationMapper;

    public JwtAuthenticationFilter(JwtService jwtService, SysUserMapper userMapper,
                                   SysUserRoleMapper userRoleMapper,
                                   AuthTokenRevocationMapper revocationMapper) {
        this.jwtService = jwtService;
        this.userMapper = userMapper;
        this.userRoleMapper = userRoleMapper;
        this.revocationMapper = revocationMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7).trim();
            if (!token.isEmpty()) {
                try {
                    authenticate(token);
                } catch (RuntimeException ex) {
                    SecurityContextHolder.clearContext();
                }
            }
        }
        chain.doFilter(request, response);
    }

    private void authenticate(String token) {
        Claims claims = jwtService.parse(token);
        String jti = claims.getId();
        Long userId = Long.valueOf(claims.getSubject());
        if (jti == null || revocationMapper.countByJti(jti) > 0) {
            throw new IllegalStateException("令牌已撤销");
        }
        SysUser user = userMapper.selectById(userId);
        if (user == null || !"ENABLED".equals(user.getStatus())) {
            throw new IllegalStateException("用户不存在或已停用");
        }
        Number tv = claims.get("tv", Number.class);
        long tokenVersion = tv == null ? 0L : tv.longValue();
        long dbTokenVersion = user.getTokenVersion() == null ? 0L : user.getTokenVersion();
        if (tokenVersion != dbTokenVersion) {
            throw new IllegalStateException("令牌版本已失效");
        }
        List<String> roles = userRoleMapper.selectRoleCodes(userId);
        List<SimpleGrantedAuthority> authorities = roles.stream()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
        Date expiration = claims.getExpiration();
        LocalDateTime expiresAt = expiration == null ? null
                : LocalDateTime.ofInstant(Instant.ofEpochMilli(expiration.getTime()), BEIJING);
        LoginUser loginUser = new LoginUser(userId, user.getUsername(), user.getDisplayName(),
                roles, jti, tokenVersion, expiresAt);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(loginUser, null, authorities));
    }
}
