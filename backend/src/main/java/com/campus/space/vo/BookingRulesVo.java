package com.campus.space.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * 预约规则只读视图：第五阶段仅提供规则桩，供 AI 规则咨询与前端校验使用；
 * 真正的业务校验在第六阶段实现。
 */
@Data
@Schema(name = "BookingRulesVo", description = "预约规则只读视图")
public class BookingRulesVo {

    @Schema(description = "休息开始时间（含）")
    private LocalTime restStart;
    @Schema(description = "休息结束时间（不含）")
    private LocalTime restEnd;
    private Long policyVersion;
    private LocalDateTime policyUpdatedAt;
    private List<RoomTypeRuleVo> roomTypes;
    @Schema(description = "尚未确认的口径说明")
    private String pendingNote;
    private LocalDateTime queriedAt;
}
