package com.campus.space.pojo;

import lombok.Data;

import java.time.LocalDateTime;

/** 预约占用的简化视图，用于时段看板判断是否被占用。 */
@Data
public class Occupancy {

    private LocalDateTime startAt;
    private LocalDateTime occupancyEndAt;
}
