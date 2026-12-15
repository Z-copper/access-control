package com.campus.space.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

/** 单个时段。 */
@Data
@AllArgsConstructor
public class SlotVo {

    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private boolean available;
    private String reasonCode;
}
