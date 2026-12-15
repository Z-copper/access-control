package com.campus.space.controller;

import com.campus.space.common.PageData;
import com.campus.space.common.Result;
import com.campus.space.dto.RoomQueryDto;
import com.campus.space.service.ScheduleService;
import com.campus.space.service.SpaceAdminService;
import com.campus.space.vo.RoomSummaryVo;
import com.campus.space.vo.ScheduleVo;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** 房间查询与时段看板（登录用户可访问；房间管理员仅见所辖楼栋）。 */
@RestController
@RequestMapping("/api/rooms")
@Tag(name = "房间查询", description = "房间列表、详情与时段看板")
public class RoomController {

    private final SpaceAdminService spaceAdminService;
    private final ScheduleService scheduleService;

    public RoomController(SpaceAdminService spaceAdminService, ScheduleService scheduleService) {
        this.spaceAdminService = spaceAdminService;
        this.scheduleService = scheduleService;
    }

    @GetMapping
    @Operation(summary = "房间分页列表", description = "可按楼栋、房间类型过滤；房间管理员仅见所辖楼栋")
    public Result<PageData<RoomSummaryVo>> list(@Valid RoomQueryDto query) {
        return Result.ok(spaceAdminService.listRooms(query));
    }

    @GetMapping("/{id}")
    @Operation(summary = "房间详情")
    public Result<RoomSummaryVo> detail(@PathVariable Long id) {
        return Result.ok(spaceAdminService.getRoom(id));
    }

    @GetMapping("/{id}/schedules")
    @Operation(summary = "房间某日时段看板", description = "综合休息时间、开放规则、例外、门锁状态与预约占用")
    public Result<ScheduleVo> schedule(@PathVariable Long id,
                                       @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return Result.ok(scheduleService.getSchedule(id, date));
    }
}
