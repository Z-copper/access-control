package com.campus.space.controller;

import com.campus.space.common.Result;
import com.campus.space.dto.LoginDto;
import com.campus.space.dto.WxBindDto;
import com.campus.space.dto.WxLoginDto;
import com.campus.space.service.AuthService;
import com.campus.space.service.WechatAuthService;
import com.campus.space.vo.LoginVo;
import com.campus.space.vo.WxBindVo;
import com.campus.space.vo.WxLoginVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 登录、退出与微信登录/绑定。 */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "认证", description = "登录、退出、微信登录与绑定")
public class AuthController {

    private final AuthService authService;
    private final WechatAuthService wechatAuthService;

    public AuthController(AuthService authService, WechatAuthService wechatAuthService) {
        this.authService = authService;
        this.wechatAuthService = wechatAuthService;
    }

    @PostMapping("/login")
    @Operation(summary = "登录", description = "校验用户名与密码，返回 JWT 令牌与用户摘要")
    public Result<LoginVo> login(@Valid @RequestBody LoginDto dto) {
        return Result.ok(authService.login(dto));
    }

    @PostMapping("/logout")
    @Operation(summary = "退出登录", description = "撤销当前令牌的 jti")
    public Result<Void> logout() {
        authService.logout();
        return Result.ok();
    }

    @PostMapping("/wx-login")
    @Operation(summary = "微信小程序登录", description = "服务端用一次性 code 换取 openid；已绑定返回令牌，未绑定返回短期一次性绑定票据")
    public Result<WxLoginVo> wxLogin(@Valid @RequestBody WxLoginDto dto) {
        return Result.ok(wechatAuthService.wxLogin(dto));
    }

    @PostMapping("/wx-bind")
    @Operation(summary = "微信绑定学生账号", description = "校验绑定票据与账号密码；绑定关系唯一；票据一次性；成功返回令牌")
    public Result<WxBindVo> wxBind(@Valid @RequestBody WxBindDto dto) {
        return Result.ok(wechatAuthService.wxBind(dto));
    }
}
