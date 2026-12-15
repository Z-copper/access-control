package com.campus.space.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 服务健康信息。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(name = "HealthVo", description = "服务健康信息")
public class HealthVo {

    @Schema(description = "服务状态", example = "UP")
    private String status;
    private String application;
    private String version;
    @Schema(description = "服务端时间（含 +08:00 偏移）")
    private LocalDateTime serverTime;
    private String profile;
    private String javaVersion;
}
