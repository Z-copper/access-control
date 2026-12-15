package com.campus.space.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import com.campus.space.config.CampusProperties;
import com.campus.space.dto.WxBindDto;
import com.campus.space.dto.WxLoginDto;
import com.campus.space.mapper.SysUserMapper;
import com.campus.space.mapper.SysUserRoleMapper;
import com.campus.space.mapper.WechatBindingMapper;
import com.campus.space.mapper.WechatBindingTicketMapper;
import com.campus.space.pojo.SysUser;
import com.campus.space.pojo.WechatBinding;
import com.campus.space.pojo.WechatBindingTicket;
import com.campus.space.security.JwtService;
import com.campus.space.service.WechatAuthService;
import com.campus.space.vo.WxBindVo;
import com.campus.space.vo.WxLoginVo;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;

/**
 * 微信登录与绑定：
 * - wx-login 用一次性 code 换取 openid（服务端调用 jscode2session）；已绑定用户直接发 JWT；
 *   未绑定用户发放短期一次性绑定票据（数据库只存 SHA-256 摘要）。
 * - wx-bind 校验票据 + 账号密码（BCrypt）+ 唯一绑定关系（微信/账号均唯一），成功才消费票据并发 JWT。
 * 日志不记录 code、密码、session_key、票据明文与 AppSecret。
 */
@Service
public class WechatAuthServiceImpl implements WechatAuthService {

    private static final Logger log = LoggerFactory.getLogger(WechatAuthServiceImpl.class);
    private static final int TICKET_MINUTES = 5;
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5)).build();

    private final WechatBindingMapper bindingMapper;
    private final WechatBindingTicketMapper ticketMapper;
    private final SysUserMapper userMapper;
    private final SysUserRoleMapper roleMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final CampusProperties properties;
    private final ObjectMapper objectMapper;

    public WechatAuthServiceImpl(WechatBindingMapper bindingMapper, WechatBindingTicketMapper ticketMapper,
                                 SysUserMapper userMapper, SysUserRoleMapper roleMapper,
                                 PasswordEncoder passwordEncoder, JwtService jwtService,
                                 CampusProperties properties, ObjectMapper objectMapper) {
        this.bindingMapper = bindingMapper;
        this.ticketMapper = ticketMapper;
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    @Override
    public WxLoginVo wxLogin(WxLoginDto dto) {
        String appId = properties.getWechat().getAppId();
        String openId = exchangeOpenId(dto.getCode().trim(), appId);
        WechatBinding binding = bindingMapper.selectByAppOpenId(appId, openId);
        if (binding != null) {
            SysUser user = userMapper.selectById(binding.getUserId());
            if (user == null || !"ENABLED".equals(user.getStatus())) {
                throw new BusinessException(ErrorCode.FORBIDDEN, "账号已停用，请联系管理员");
            }
            List<String> roles = roleMapper.selectRoleCodes(user.getId());
            if (!roles.contains("STUDENT")) {
                throw new BusinessException(ErrorCode.FORBIDDEN, "仅学生账号可使用小程序");
            }
            long tokenVersion = user.getTokenVersion() == null ? 0L : user.getTokenVersion();
            JwtService.IssuedToken issued = jwtService.issue(user.getId(), user.getUsername(), roles, tokenVersion);
            return new WxLoginVo(issued.token(), issued.expiresAt(), false, null, null);
        }
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = now.plusMinutes(TICKET_MINUTES);
        String ticket = newTicket();
        WechatBindingTicket row = new WechatBindingTicket();
        row.setTicketHash(sha256(ticket));
        row.setAppId(appId);
        row.setOpenId(openId);
        row.setCreatedAt(now);
        row.setExpiresAt(expiresAt);
        ticketMapper.insert(row);
        return new WxLoginVo(null, null, true, ticket, expiresAt);
    }

    @Override
    @Transactional
    public WxBindVo wxBind(WxBindDto dto) {
        WechatBindingTicket ticket = ticketMapper.selectByHashForUpdate(sha256(dto.getBindingTicket().trim()));
        LocalDateTime now = LocalDateTime.now();
        if (ticket == null) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED, "绑定票据无效，请重新进行微信登录");
        }
        if (ticket.getConsumedAt() != null) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED, "绑定票据已使用，请重新进行微信登录");
        }
        if (!now.isBefore(ticket.getExpiresAt())) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED, "绑定票据已过期，请重新进行微信登录");
        }
        SysUser user = userMapper.selectOne(new QueryWrapper<SysUser>()
                .eq("username", dto.getUsername().trim()));
        if (user == null || !passwordEncoder.matches(dto.getPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED, "学号/用户名或密码错误");
        }
        if (!"ENABLED".equals(user.getStatus())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "账号已停用，请联系管理员");
        }
        List<String> roles = roleMapper.selectRoleCodes(user.getId());
        if (!roles.contains("STUDENT")) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "仅学生账号可绑定小程序");
        }
        WechatBinding openIdBinding = bindingMapper.selectByAppOpenId(ticket.getAppId(), ticket.getOpenId());
        if (openIdBinding != null && !openIdBinding.getUserId().equals(user.getId())) {
            throw new BusinessException(ErrorCode.CONFLICT, "该微信已绑定其他账号");
        }
        WechatBinding userBinding = bindingMapper.selectByUserId(user.getId());
        if (userBinding != null && !(userBinding.getAppId().equals(ticket.getAppId())
                && userBinding.getOpenId().equals(ticket.getOpenId()))) {
            throw new BusinessException(ErrorCode.CONFLICT, "该账号已绑定其他微信");
        }
        if (openIdBinding == null && userBinding == null) {
            WechatBinding binding = new WechatBinding();
            binding.setUserId(user.getId());
            binding.setAppId(ticket.getAppId());
            binding.setOpenId(ticket.getOpenId());
            binding.setBoundAt(now);
            try {
                bindingMapper.insert(binding);
            } catch (DuplicateKeyException ex) {
                throw new BusinessException(ErrorCode.CONFLICT, "该微信或账号已绑定其他关系，请重新登录后重试");
            }
        }
        int consumed = ticketMapper.consume(ticket.getId(), user.getId(), now);
        if (consumed == 0) {
            throw new BusinessException(ErrorCode.CONFLICT, "绑定票据状态已变化，请重新进行微信登录");
        }
        long tokenVersion = user.getTokenVersion() == null ? 0L : user.getTokenVersion();
        JwtService.IssuedToken issued = jwtService.issue(user.getId(), user.getUsername(), roles, tokenVersion);
        log.info("微信绑定成功: userId={}, appId={}", user.getId(), ticket.getAppId());
        return new WxBindVo(issued.token(), issued.expiresAt());
    }

    private String exchangeOpenId(String code, String appId) {
        String secret = properties.getWechat().getAppSecret();
        if (secret == null || secret.isBlank()) {
            throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE, "微信登录未配置（WECHAT_APP_SECRET）");
        }
        String base = properties.getWechat().getApiBase();
        if (base == null || base.isBlank()) {
            base = "https://api.weixin.qq.com";
        }
        String url = base + "/sns/jscode2session?appid=" + enc(appId) + "&secret=" + enc(secret)
                + "&js_code=" + enc(code) + "&grant_type=authorization_code";
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(5)).GET().build();
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                log.warn("微信 jscode2session 返回 HTTP {}", response.statusCode());
                throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE, "微信登录服务暂不可用，请稍后重试");
            }
            JsonNode node = objectMapper.readTree(response.body());
            int errcode = node.path("errcode").asInt(0);
            String openId = node.path("openid").asText("");
            if (errcode != 0 || openId.isBlank()) {
                String message = node.path("errmsg").asText("");
                throw new BusinessException(ErrorCode.UNAUTHENTICATED,
                        "微信登录失败" + (message.isBlank() ? "" : "：" + message.substring(0, Math.min(80, message.length()))));
            }
            return openId;
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            log.warn("微信 jscode2session 调用失败: {}", ex.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE, "微信登录服务暂不可用，请稍后重试");
        }
    }

    private static String enc(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    private static String newTicket() {
        byte[] buffer = new byte[32];
        new SecureRandom().nextBytes(buffer);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buffer);
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
