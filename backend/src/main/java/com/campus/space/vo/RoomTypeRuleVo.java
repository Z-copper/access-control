package com.campus.space.vo;

import lombok.Data;

/**
 * 房间类型规则（只读展示）。
 */
@Data
public class RoomTypeRuleVo {

    private String typeCode;
    private String typeName;
    private Boolean requiresApproval;
    private Integer maxDurationMinutes;
    private Integer slotMinutes;
    private Integer maxAdvanceDays;
    private Integer dailyLimit;
    private Integer cancelBeforeMinutes;
    private Integer passwordEarlyMinutes;
    private Integer checkinDeadlineMinutes;
    private Integer receiptTtlSeconds;
}
