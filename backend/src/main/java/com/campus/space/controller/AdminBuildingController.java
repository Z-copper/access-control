package com.campus.space.controller;

import com.campus.space.common.PageData;
import com.campus.space.common.Result;
import com.campus.space.dto.BuildingCreateDto;
import com.campus.space.dto.PageQueryDto;
import com.campus.space.service.SpaceAdminService;
import com.campus.space.service.UserAdminService;
import com.campus.space.vo.BuildingCreatedVo;
import com.campus.space.vo.BuildingVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 楼栋查询与新建：系统管理员看全部，房间管理员仅看所辖楼栋；新建仅系统管理员。 */
@RestController
@RequestMapping("/api/admin/buildings")
@Tag(name = "楼栋", description = "楼栋查询与新建（管理员）")
public class AdminBuildingController {

    private final UserAdminService userAdminService;
    private final SpaceAdminService spaceAdminService;

    public AdminBuildingController(UserAdminService userAdminService, SpaceAdminService spaceAdminService) {
        this.userAdminService = userAdminService;
        this.spaceAdminService = spaceAdminService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ROOM_ADMIN', 'SYSTEM_ADMIN')")
    @Operation(summary = "楼栋分页列表", description = "房间管理员仅返回所辖楼栋")
    public Result<PageData<BuildingVo>> list(@Valid PageQueryDto query) {
        return Result.ok(userAdminService.listBuildings(query));
    }

    @PostMapping
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Operation(summary = "新建楼栋", description = "编号唯一；冲突返回 409")
    public Result<BuildingCreatedVo> create(@Valid @RequestBody BuildingCreateDto dto) {
        return Result.ok(spaceAdminService.createBuilding(dto));
    }
}
