package com.campus.space.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 房间开放例外（room_exception）。 */
@Data
@TableName("room_exception")
public class RoomException {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long roomId;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private String exceptionType;
    private String reason;
    private Long createdBy;
    private LocalDateTime createdAt;
    private String status;
    private LocalDateTime revokedAt;
    private Long revokedBy;
    private String revokeReason;
}
