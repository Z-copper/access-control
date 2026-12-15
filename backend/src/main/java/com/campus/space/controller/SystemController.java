package com.campus.space.controller;

import com.campus.space.common.Result;
import com.campus.space.service.SystemService;
import com.campus.space.vo.BookingRulesVo;
import com.campus.space.vo.ConfigCheckVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 系统自检与只读规则桩。
 *
 * <p>第五阶段只提供“配置是否就绪”和“规则读取”两类只读接口；
 * 第六阶段在此基础上实现 AI 规则咨询所需的只读服务。</p>
 */
@RestController
@RequestMapping("/api/system")
@Tag(name = "系统自检", description = "配置自检与预约规则只读视图")
public class SystemController {

    private final SystemService systemService;

    public SystemController(SystemService systemService) {
        this.systemService = systemService;
    }

    @GetMapping("/config-check")
    @Operation(summary = "配置自检", description = "只报告敏感配置是否存在，不返回任何取值")
    public Result<ConfigCheckVo> configCheck() {
        return Result.ok(systemService.configCheck());
    }

    @GetMapping("/rules")
    @Operation(summary = "预约规则只读视图", description = "读取 room_type 与休息时间配置，供前端与 AI 规则咨询使用")
    public Result<BookingRulesVo> rules() {
        return Result.ok(systemService.bookingRules());
    }
}
