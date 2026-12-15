package com.campus.space.config;

import com.campus.space.common.ErrorCode;
import com.campus.space.common.Result;
import com.campus.space.common.TraceContext;
import com.campus.space.security.JwtAuthenticationFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.nio.charset.StandardCharsets;

/**
 * 安全配置：无状态 JWT。第四阶段契约中的公开路径（登录、健康检查、配置自检、接口文档）放行，
 * 其余接口必须携带有效令牌；细粒度角色授权由 @PreAuthorize 完成。
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtAuthenticationFilter jwtFilter,
                                                   ObjectMapper objectMapper) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> {
                })
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/health/**", "/api/system/**", "/api/auth/login",
                                "/api/auth/wx-login", "/api/auth/wx-bind").permitAll()
                        .requestMatchers("/api/device/**").permitAll()
                        .requestMatchers("/actuator/health/**", "/v3/api-docs/**", "/swagger-ui/**",
                                "/swagger-ui.html", "/error").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint((request, response, ex) -> {
                            if (!response.isCommitted()) {
                                writeError(response, objectMapper, HttpServletResponse.SC_UNAUTHORIZED,
                                        ErrorCode.UNAUTHENTICATED, "未登录或登录已失效");
                            }
                        })
                        .accessDeniedHandler((request, response, ex) -> {
                            if (!response.isCommitted()) {
                                writeError(response, objectMapper, HttpServletResponse.SC_FORBIDDEN,
                                        ErrorCode.FORBIDDEN, "无权限访问该资源");
                            }
                        }))
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .logout(logout -> logout.disable());
        return http.build();
    }

    private void writeError(HttpServletResponse response, ObjectMapper objectMapper, int status,
                            ErrorCode errorCode, String message) {
        try {
            Result<Void> body = Result.fail(errorCode, message);
            response.setStatus(status);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setHeader(TraceContext.TRACE_ID_HEADER,
                    body.getTraceId() == null ? "" : body.getTraceId());
            response.getWriter().write(objectMapper.writeValueAsString(body));
        } catch (Exception ignored) {
            // 写响应失败时不再抛出，避免覆盖原始认证错误
        }
    }
}
