package com.campus.space.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 数据库连通性检查结果；失败时只给出可理解的原因，不包含账号或密码。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "DbHealthVo", description = "数据库连通性")
public class DbHealthVo {

    private boolean connected;
    @Schema(description = "当前数据库名")
    private String database;
    private String product;
    private String productVersion;
    @Schema(description = "当前库中的表数量，用于核对建表脚本是否已执行")
    private int tableCount;
    private LocalDateTime checkedAt;
    private long latencyMs;
    @Schema(description = "连接失败时的可读原因，不含凭证")
    private String message;
}
