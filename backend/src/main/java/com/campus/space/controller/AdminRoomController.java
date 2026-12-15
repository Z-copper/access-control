package com.campus.space.controller;

import com.campus.space.common.Result;
import com.campus.space.dto.RoomCreateDto;
import com.campus.space.dto.RoomUpdateDto;
import com.campus.space.service.SpaceAdminService;
import com.campus.space.vo.RoomSummaryVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 房间维护：房间管理员仅限所辖楼栋。 */
@RestController
@RequestMapping("/api/admin/rooms")
@PreAuthorize("hasAnyRole('ROOM_ADMIN', 'SYSTEM_ADMIN')")
@Tag(name = "房间维护", description = "仅房间管理员（所辖楼栋）与系统管理员")
public class AdminRoomController {

    private final SpaceAdminService spaceAdminService;

    public AdminRoomController(SpaceAdminService spaceAdminService) {
        this.spaceAdminService = spaceAdminService;
    }

    @PostMapping
    @Operation(summary = "新建房间", description = "房间新建与门锁配置分开")
    public Result<RoomSummaryVo> create(@Valid @RequestBody RoomCreateDto dto) {
        return Result.ok(spaceAdminService.createRoom(dto));
    }

    @PutMapping("/{id}")
    @Operation(summary = "修改房间", description = "可修改名称、容量与状态；关闭房间不自动取消已有预约")
    public Result<RoomSummaryVo> update(@PathVariable Long id, @Valid @RequestBody RoomUpdateDto dto) {
        return Result.ok(spaceAdminService.updateRoom(id, dto));
    }
}
