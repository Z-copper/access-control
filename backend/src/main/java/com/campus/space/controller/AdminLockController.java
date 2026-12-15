package com.campus.space.controller;

import com.campus.space.common.PageData;
import com.campus.space.common.Result;
import com.campus.space.dto.LockBindingDto;
import com.campus.space.dto.LockCreateDto;
import com.campus.space.dto.LockQueryDto;
import com.campus.space.dto.LockStatusDto;
import com.campus.space.service.SpaceAdminService;
import com.campus.space.vo.LockCreatedVo;
import com.campus.space.vo.LockVo;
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

/** 门锁维护（仅假设门锁与当前绑定；不返回任何设备凭证）。 */
@RestController
@RequestMapping("/api/admin/locks")
@Tag(name = "门锁维护", description = "门锁列表、绑定与状态")
public class AdminLockController {

    private final SpaceAdminService spaceAdminService;

    public AdminLockController(SpaceAdminService spaceAdminService) {
        this.spaceAdminService = spaceAdminService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ROOM_ADMIN', 'SYSTEM_ADMIN')")
    @Operation(summary = "门锁分页列表", description = "房间管理员仅见所辖楼栋及未绑定门锁")
    public Result<PageData<LockVo>> list(@Valid LockQueryDto query) {
        return Result.ok(spaceAdminService.listLocks(query));
    }

    @PostMapping
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    @Operation(summary = "新建门锁", description = "初始不绑定房间、不带凭证")
    public Result<LockCreatedVo> create(@Valid @RequestBody LockCreateDto dto) {
        return Result.ok(spaceAdminService.createLock(dto));
    }

    @PutMapping("/{id}/binding")
    @PreAuthorize("hasAnyRole('ROOM_ADMIN', 'SYSTEM_ADMIN')")
    @Operation(summary = "绑定或解绑门锁", description = "roomId 为 null 表示解绑；新旧房间均须授权")
    public Result<LockVo> bind(@PathVariable Long id, @RequestBody LockBindingDto dto) {
        return Result.ok(spaceAdminService.bindLock(id, dto));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ROOM_ADMIN', 'SYSTEM_ADMIN')")
    @Operation(summary = "修改门锁状态", description = "必须填写原因；故障或停用会暂停该房间新预约与开锁")
    public Result<LockVo> status(@PathVariable Long id, @Valid @RequestBody LockStatusDto dto) {
        return Result.ok(spaceAdminService.updateLockStatus(id, dto));
    }
}
