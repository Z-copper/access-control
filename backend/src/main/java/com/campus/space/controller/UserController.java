package com.campus.space.controller;

import com.campus.space.common.Result;
import com.campus.space.service.AuthService;
import com.campus.space.vo.MeVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 本人信息。 */
@RestController
@RequestMapping("/api/users")
@Tag(name = "本人信息", description = "当前登录用户")
public class UserController {

    private final AuthService authService;

    public UserController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/me")
    @Operation(summary = "本人信息", description = "返回当前登录用户信息、角色与管理员楼栋范围")
    public Result<MeVo> me() {
        return Result.ok(authService.me());
    }
}
