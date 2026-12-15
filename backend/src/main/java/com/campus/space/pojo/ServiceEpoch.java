package com.campus.space.pojo;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 服务运行轮次（service_epoch）。 */
@Data
@TableName("service_epoch")
public class ServiceEpoch {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String instanceToken;
    private String status;
    private LocalDateTime startedAt;
    private LocalDateTime lastHealthyAt;
    private LocalDateTime closedAt;
}
