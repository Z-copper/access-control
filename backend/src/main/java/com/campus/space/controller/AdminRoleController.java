package com.campus.space.controller;

import com.campus.space.common.Result;
import com.campus.space.service.UserAdminService;
import com.campus.space.vo.RoleVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 角色列表。 */
@RestController
@RequestMapping("/api/admin/roles")
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@Tag(name = "角色", description = "系统管理员读取角色")
public class AdminRoleController {

    private final UserAdminService userAdminService;

    public AdminRoleController(UserAdminService userAdminService) {
        this.userAdminService = userAdminService;
    }

    @GetMapping
    @Operation(summary = "角色列表")
    public Result<Map<String, List<RoleVo>>> list() {
        Map<String, List<RoleVo>> data = new LinkedHashMap<>();
        data.put("roles", userAdminService.listRoles());
        return Result.ok(data);
    }
}
