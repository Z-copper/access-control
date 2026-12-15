package com.campus.space.controller;

import com.campus.space.common.PageData;
import com.campus.space.common.Result;
import com.campus.space.dto.AdminBuildingsDto;
import com.campus.space.dto.UserCreateDto;
import com.campus.space.dto.UserQueryDto;
import com.campus.space.dto.UserRolesDto;
import com.campus.space.dto.UserStatusDto;
import com.campus.space.service.UserAdminService;
import com.campus.space.vo.UserBuildingsVo;
import com.campus.space.vo.UserCreatedVo;
import com.campus.space.vo.UserRolesVo;
import com.campus.space.vo.UserSummaryVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 系统管理员用户管理。 */
@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasRole('SYSTEM_ADMIN')")
@Tag(name = "用户管理", description = "仅系统管理员")
public class AdminUserController {

    private final UserAdminService userAdminService;

    public AdminUserController(UserAdminService userAdminService) {
        this.userAdminService = userAdminService;
    }

    @GetMapping
    @Operation(summary = "用户分页列表")
    public Result<PageData<UserSummaryVo>> list(@Valid UserQueryDto query) {
        return Result.ok(userAdminService.list(query));
    }

    @PostMapping
    @Operation(summary = "创建用户", description = "初始密码只以 BCrypt 哈希保存")
    public Result<UserCreatedVo> create(@Valid @RequestBody UserCreateDto dto) {
        return Result.ok(userAdminService.create(dto));
    }

    @PutMapping("/{id}/status")
    @Operation(summary = "启用或停用用户", description = "停用后其令牌立即失效")
    public Result<UserCreatedVo> updateStatus(@PathVariable Long id, @Valid @RequestBody UserStatusDto dto) {
        return Result.ok(userAdminService.updateStatus(id, dto));
    }

    @PutMapping("/{id}/role")
    @Operation(summary = "按完整列表替换用户角色")
    public Result<UserRolesVo> replaceRoles(@PathVariable Long id, @Valid @RequestBody UserRolesDto dto) {
        return Result.ok(userAdminService.replaceRoles(id, dto));
    }

    @GetMapping("/{id}/buildings")
    @Operation(summary = "查询管理员楼栋范围")
    public Result<UserBuildingsVo> getBuildings(@PathVariable Long id) {
        return Result.ok(userAdminService.getBuildings(id));
    }

    @PutMapping("/{id}/buildings")
    @Operation(summary = "按完整列表替换管理员楼栋范围")
    public Result<UserBuildingsVo> replaceBuildings(@PathVariable Long id,
                                                    @Valid @RequestBody AdminBuildingsDto dto) {
        return Result.ok(userAdminService.replaceBuildings(id, dto));
    }
}
