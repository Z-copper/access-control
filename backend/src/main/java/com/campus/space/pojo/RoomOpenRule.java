package com.campus.space.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalTime;

/** 房间周期开放规则（room_open_rule）。 */
@Data
@TableName("room_open_rule")
public class RoomOpenRule {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long roomId;
    private Integer weekday;
    private LocalTime startTime;
    private LocalTime endTime;
    private String status;
}
