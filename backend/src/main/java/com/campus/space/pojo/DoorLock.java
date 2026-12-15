package com.campus.space.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 假设门锁（door_lock），当前绑定关系保存在 room_id（可空且唯一）。 */
@Data
@TableName("door_lock")
public class DoorLock {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String deviceCode;
    private Long roomId;
    private String status;
    private byte[] credentialHash;
    private Integer credentialVersion;
    private Integer failedPasswordCount;
    private LocalDateTime lockedUntil;
    private LocalDateTime lastSeenAt;
}
