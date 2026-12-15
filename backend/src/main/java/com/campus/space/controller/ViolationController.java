package com.campus.space.controller;

import com.campus.space.common.PageData;
import com.campus.space.common.Result;
import com.campus.space.dto.PageQueryDto;
import com.campus.space.service.ViolationService;
import com.campus.space.vo.ViolationVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 本人违约记录查询。 */
@RestController
@RequestMapping("/api/violations")
@Tag(name = "违约记录", description = "学生本人违约查询")
public class ViolationController {

    private final ViolationService violationService;

    public ViolationController(ViolationService violationService) {
        this.violationService = violationService;
    }

    @GetMapping
    @Operation(summary = "本人违约记录分页查询", description = "仅本人；包含撤销后的处理信息")
    public Result<PageData<ViolationVo>> list(@Valid PageQueryDto query) {
        return Result.ok(violationService.list(query));
    }
}
