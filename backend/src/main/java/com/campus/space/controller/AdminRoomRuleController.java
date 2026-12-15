package com.campus.space.controller;

import com.campus.space.common.PageData;
import com.campus.space.common.Result;
import com.campus.space.dto.ExceptionQueryDto;
import com.campus.space.dto.OpeningRulesDto;
import com.campus.space.dto.RoomExceptionCreateDto;
import com.campus.space.dto.RoomExceptionRevokeDto;
import com.campus.space.service.SpaceAdminService;
import com.campus.space.vo.ExceptionVo;
import com.campus.space.vo.OpeningRulesVo;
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

/** 开放规则与开放例外维护。 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasAnyRole('ROOM_ADMIN', 'SYSTEM_ADMIN')")
@Tag(name = "开放规则与例外", description = "房间管理员（所辖楼栋）与系统管理员")
public class AdminRoomRuleController {

    private final SpaceAdminService spaceAdminService;

    public AdminRoomRuleController(SpaceAdminService spaceAdminService) {
        this.spaceAdminService = spaceAdminService;
    }

    @GetMapping("/rooms/{roomId}/opening-rules")
    @Operation(summary = "查询房间开放规则")
    public Result<OpeningRulesVo> rules(@PathVariable Long roomId) {
        return Result.ok(spaceAdminService.getOpeningRules(roomId));
    }

    @PutMapping("/rooms/{roomId}/opening-rules")
    @Operation(summary = "按完整集合替换开放规则", description = "时间需合法、不重叠且不得与校园休息时间冲突")
    public Result<OpeningRulesVo> replaceRules(@PathVariable Long roomId,
                                               @Valid @RequestBody OpeningRulesDto dto) {
        return Result.ok(spaceAdminService.replaceOpeningRules(roomId, dto));
    }

    @GetMapping("/rooms/{roomId}/exceptions")
    @Operation(summary = "查询房间开放例外（分页，可按区间过滤）")
    public Result<PageData<ExceptionVo>> exceptions(@PathVariable Long roomId,
                                                    @Valid ExceptionQueryDto query) {
        return Result.ok(spaceAdminService.listExceptions(roomId, query));
    }

    @PostMapping("/rooms/{roomId}/exceptions")
    @Operation(summary = "新建开放例外", description = "OPEN 例外不得绕开校园休息时间；CLOSED 例外保留已有预约")
    public Result<ExceptionVo> createException(@PathVariable Long roomId,
                                               @Valid @RequestBody RoomExceptionCreateDto dto) {
        return Result.ok(spaceAdminService.createException(roomId, dto));
    }

    @PostMapping("/room-exceptions/{id}/revoke")
    @Operation(summary = "撤销开放例外", description = "软撤销，保留操作人、时间与原因")
    public Result<ExceptionVo> revokeException(@PathVariable Long id,
                                               @Valid @RequestBody RoomExceptionRevokeDto dto) {
        return Result.ok(spaceAdminService.revokeException(id, dto));
    }
}
