package com.campus.space.controller;

import com.campus.space.common.Result;
import com.campus.space.dto.ViolationRevokeDto;
import com.campus.space.service.ViolationService;
import com.campus.space.vo.ViolationRevokeVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 管理员撤销违约（保留原记录与处理信息）。 */
@RestController
@RequestMapping("/api/admin/violations")
@PreAuthorize("hasAnyRole('ROOM_ADMIN', 'SYSTEM_ADMIN')")
@Tag(name = "违约管理", description = "管理员撤销违约")
public class ViolationAdminController {

    private final ViolationService violationService;

    public ViolationAdminController(ViolationService violationService) {
        this.violationService = violationService;
    }

    @PostMapping("/{id}/revoke")
    @Operation(summary = "撤销违约", description = "仅辖区；ACTIVE→REVOKED 并记录处理人、时间、原因；重复请求幂等；需 Idempotency-Key")
    public Result<ViolationRevokeVo> revoke(@PathVariable Long id,
                                            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                                            @Valid @RequestBody ViolationRevokeDto dto) {
        return Result.ok(violationService.revoke(id, dto, idempotencyKey));
    }
}
