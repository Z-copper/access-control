package com.campus.space.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 配置自检结果：只报告敏感项“是否已提供”，绝不返回取值。
 */
@Data
@Schema(name = "ConfigCheckVo", description = "配置自检（不含敏感值）")
public class ConfigCheckVo {

    @Schema(description = "当前激活的 Spring Profile")
    private String activeProfile;
    private String timeZone;
    @Schema(description = "DEEPSEEK_API_KEY 是否已提供")
    private boolean deepseekApiKeyPresent;
    private String deepseekModel;
    private String deepseekBaseUrl;
    @Schema(description = "JWT_SECRET 是否已提供")
    private boolean jwtSecretPresent;
    @Schema(description = "PASSWORD_DERIVE_SECRET 是否已提供")
    private boolean passwordSecretPresent;
    private String passwordKeyId;
    @Schema(description = "WECHAT_APP_ID 是否已提供")
    private boolean wechatAppIdPresent;
    @Schema(description = "WECHAT_APP_SECRET 是否已提供")
    private boolean wechatAppSecretPresent;
    @Schema(description = "提示信息，说明未配置项对功能的影响")
    private String note;
}
