package com.campus.space.controller;

import com.campus.space.common.Result;
import com.campus.space.service.SystemService;
import com.campus.space.vo.DbHealthVo;
import com.campus.space.vo.HealthVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 健康检查与数据库连通性：用于第五阶段连接验证与部署前自检。
 */
@RestController
@RequestMapping("/api/health")
@Tag(name = "健康检查", description = "服务与数据库连通性")
public class HealthController {

    private final SystemService systemService;

    public HealthController(SystemService systemService) {
        this.systemService = systemService;
    }

    @GetMapping
    @Operation(summary = "服务健康检查", description = "返回服务状态、版本与服务器时间")
    public Result<HealthVo> health() {
        return Result.ok(systemService.health());
    }

    @GetMapping("/db")
    @Operation(summary = "数据库连通性检查", description = "返回数据库版本、当前库与表数量；失败时给出可读原因")
    public Result<DbHealthVo> databaseHealth() {
        return Result.ok(systemService.databaseHealth());
    }
}
