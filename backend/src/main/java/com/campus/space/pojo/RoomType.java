package com.campus.space.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 房间类型及默认业务规则（room_type）。
 *
 * <p>本表承载单次最长时长、粒度、每日上限、取消截止、密码提前生效、签到截止与回执时长，
 * 是第六阶段校验规则的配置来源。</p>
 */
@Data
@TableName("room_type")
public class RoomType {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String typeCode;
    private String typeName;
    /** 是否需要审核：0 否，1 是。 */
    private Boolean requiresApproval;
    private Integer maxDurationMinutes;
    private Integer slotMinutes;
    private Integer maxAdvanceDays;
    /** 单人每日上限，NULL 表示未设置上限。 */
    private Integer dailyLimit;
    private Integer cancelBeforeMinutes;
    private Integer passwordEarlyMinutes;
    private Integer checkinDeadlineMinutes;
    private Integer receiptTtlSeconds;
}
