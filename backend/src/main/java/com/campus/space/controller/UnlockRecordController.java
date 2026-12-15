package com.campus.space.controller;

import com.campus.space.common.PageData;
import com.campus.space.common.Result;
import com.campus.space.dto.UnlockRecordQueryDto;
import com.campus.space.service.AccessService;
import com.campus.space.vo.UnlockRecordVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 开锁记录查询：学生仅本人预约，房间管理员仅所辖楼栋，系统管理员全部；不返回密码或设备凭证。 */
@RestController
@RequestMapping("/api/unlock-records")
@Tag(name = "开锁记录", description = "按角色范围查询验证与回执事件")
public class UnlockRecordController {

    private final AccessService accessService;

    public UnlockRecordController(AccessService accessService) {
        this.accessService = accessService;
    }

    @GetMapping
    @Operation(summary = "开锁记录分页查询", description = "可按预约过滤；范围由登录态与楼栋授权决定")
    public Result<PageData<UnlockRecordVo>> list(@Valid UnlockRecordQueryDto query) {
        return Result.ok(accessService.records(query));
    }
}
