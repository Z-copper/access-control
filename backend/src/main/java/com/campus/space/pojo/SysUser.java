package com.campus.space.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 用户（sys_user）。密码只保存 BCrypt 哈希，不保存明文。 */
@Data
@TableName("sys_user")
public class SysUser {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String studentNumber;
    private String passwordHash;
    private String displayName;
    private String status;
    private Long tokenVersion;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
