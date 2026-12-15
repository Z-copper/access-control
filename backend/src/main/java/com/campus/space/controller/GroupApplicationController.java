package com.campus.space.controller;

import com.campus.space.common.PageData;
import com.campus.space.common.Result;
import com.campus.space.dto.GroupApplicationCreateDto;
import com.campus.space.dto.GroupApplicationQueryDto;
import com.campus.space.dto.GroupCancelDto;
import com.campus.space.dto.GroupReviewDto;
import com.campus.space.service.GroupApplicationService;
import com.campus.space.vo.GroupApplicationVo;
import com.campus.space.vo.GroupCancelVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 活动室团体申请：学生提交/修改/撤回/取消，管理员审核（通过时复验并生成预约）。 */
@RestController
@RequestMapping("/api/group-applications")
@Tag(name = "活动室申请", description = "团体申请、审核、修改与取消")
public class GroupApplicationController {

    private final GroupApplicationService groupApplicationService;

    public GroupApplicationController(GroupApplicationService groupApplicationService) {
        this.groupApplicationService = groupApplicationService;
    }

    @PostMapping
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "提交活动室申请", description = "仅活动室；人数 1 至容量；待审核不占房；按使用日每日最多 3 次；需 Idempotency-Key")
    public Result<GroupApplicationVo> create(
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody GroupApplicationCreateDto dto) {
        return Result.ok(groupApplicationService.create(dto, idempotencyKey));
    }

    @GetMapping
    @Operation(summary = "申请分页查询", description = "学生仅本人；房间管理员仅辖区；系统管理员全部")
    public Result<PageData<GroupApplicationVo>> list(@Valid GroupApplicationQueryDto query) {
        return Result.ok(groupApplicationService.list(query));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "修改待审核申请", description = "仅本人待审核状态可修改；审核后不可修改；需 Idempotency-Key")
    public Result<GroupApplicationVo> update(@PathVariable Long id,
                                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                                             @Valid @RequestBody GroupApplicationCreateDto dto) {
        return Result.ok(groupApplicationService.update(id, dto, idempotencyKey));
    }

    @PostMapping("/{id}/review")
    @PreAuthorize("hasAnyRole('ROOM_ADMIN', 'SYSTEM_ADMIN')")
    @Operation(summary = "审核活动室申请", description = "APPROVE 时加锁复验时间/容量/资源/冲突并生成预约；REJECT 必须填写原因；需 Idempotency-Key")
    public Result<GroupApplicationVo> review(@PathVariable Long id,
                                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                                             @Valid @RequestBody GroupReviewDto dto) {
        return Result.ok(groupApplicationService.review(id, dto, idempotencyKey));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('STUDENT')")
    @Operation(summary = "撤回/取消申请", description = "待审核撤回；已通过按活动室取消截止联动预约；成功后返还次数；需 Idempotency-Key")
    public Result<GroupCancelVo> cancel(@PathVariable Long id,
                                        @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
                                        @Valid @RequestBody(required = false) GroupCancelDto dto) {
        return Result.ok(groupApplicationService.cancel(id, dto == null ? new GroupCancelDto() : dto, idempotencyKey));
    }
}
