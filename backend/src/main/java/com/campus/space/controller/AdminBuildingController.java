package com.campus.space.controller;

import com.campus.space.common.PageData;
import com.campus.space.common.Result;
import com.campus.space.dto.PageQueryDto;
import com.campus.space.service.UserAdminService;
import com.campus.space.vo.BuildingVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 楼栋查询：系统管理员看全部，房间管理员仅看所辖楼栋。 */
@RestController
@RequestMapping("/api/admin/buildings")
@Tag(name = "楼栋", description = "楼栋查询（管理员）")
public class AdminBuildingController {

    private final UserAdminService userAdminService;

    public AdminBuildingController(UserAdminService userAdminService) {
        this.userAdminService = userAdminService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ROOM_ADMIN', 'SYSTEM_ADMIN')")
    @Operation(summary = "楼栋分页列表", description = "房间管理员仅返回所辖楼栋")
    public Result<PageData<BuildingVo>> list(@Valid PageQueryDto query) {
        return Result.ok(userAdminService.listBuildings(query));
    }
}
