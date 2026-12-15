package com.campus.space.controller;

import com.campus.space.common.Result;
import com.campus.space.dto.LoginDto;
import com.campus.space.service.AuthService;
import com.campus.space.vo.LoginVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 登录与退出。 */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "认证", description = "登录与退出")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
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
}
