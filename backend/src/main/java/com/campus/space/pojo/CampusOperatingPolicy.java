package com.campus.space.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * 校园统一休息时间规则（campus_operating_policy），单例表 id=1。
 */
@Data
@TableName("campus_operating_policy")
public class CampusOperatingPolicy {

    @TableId(type = IdType.INPUT)
    private Integer id;
    /** 每日休息开始时间（含），例如 22:00。 */
    private LocalTime restStart;
    /** 次日休息结束时间（不含），例如 06:00。 */
    private LocalTime restEnd;
    private Long policyVersion;
    private Long updatedBy;
    private LocalDateTime updatedAt;
}
