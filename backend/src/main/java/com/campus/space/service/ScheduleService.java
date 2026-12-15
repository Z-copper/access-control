package com.campus.space.service;

import com.campus.space.vo.ScheduleVo;

import java.time.LocalDate;

/** 房间时段看板：综合资源状态、门锁状态、校园休息时间、开放规则、例外与预约占用。 */
public interface ScheduleService {

    ScheduleVo getSchedule(Long roomId, LocalDate date);
}
