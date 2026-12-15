package com.campus.space.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 活动室团体申请（group_application）。 */
@Data
@TableName("group_application")
public class GroupApplication {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long applicantId;
    private Long roomId;
    private String groupName;
    private String eventName;
    private Integer expectedPeople;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private String status;
    private Long reviewerId;
    private String reviewComment;
    private LocalDateTime reviewedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime withdrawnAt;
    private Long withdrawnBy;
    private LocalDateTime cancelledAt;
    private Long cancelledBy;
}
