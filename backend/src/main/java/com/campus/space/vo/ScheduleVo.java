package com.campus.space.vo;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

/** 房间某日的时段看板。 */
@Data
public class ScheduleVo {

    private LocalDate date;
    private List<SlotVo> slots;
}
