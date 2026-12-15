package com.campus.space.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 项目配置：只放非敏感项与敏感项的环境变量占位，密钥值一律不写入源码与日志。
 */
@ConfigurationProperties(prefix = "campus")
public class CampusProperties {

    private String timeZone = "Asia/Shanghai";
    private final Password password = new Password();
    private final Jwt jwt = new Jwt();
    private final Deepseek deepseek = new Deepseek();
    private final Wechat wechat = new Wechat();

    public String getTimeZone() {
        return timeZone;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }

    public Password getPassword() {
        return password;
    }

    public Jwt getJwt() {
        return jwt;
    }

    public Deepseek getDeepseek() {
        return deepseek;
    }

    public Wechat getWechat() {
        return wechat;
    }

    /** 开门密码派生参数：只保存密钥标识，密钥值来自环境变量。 */
    public static class Password {
        private String keyId = "k1";
        private String secret = "";

        public String getKeyId() {
            return keyId;
        }

        public void setKeyId(String keyId) {
            this.keyId = keyId;
        }

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }
    }

    /** 登录令牌参数。 */
    public static class Jwt {
        private String secret = "";
        private int ttlMinutes = 120;

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public int getTtlMinutes() {
            return ttlMinutes;
        }

        public void setTtlMinutes(int ttlMinutes) {
            this.ttlMinutes = ttlMinutes;
        }
    }

    /** DeepSeek 接入参数：密钥仅从 DEEPSEEK_API_KEY 读取。 */
    public static class Deepseek {
        private String baseUrl = "https://api.deepseek.com";
        private String model = "deepseek-chat";
        private int timeoutSeconds = 20;
        private String apiKey = "";

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getModel() {
            return model;
        }

        public void setModel(String model) {
            this.model = model;
        }

        public int getTimeoutSeconds() {
            return timeoutSeconds;
        }

        public void setTimeoutSeconds(int timeoutSeconds) {
            this.timeoutSeconds = timeoutSeconds;
        }

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }
    }

    /** 微信小程序参数：AppID/AppSecret 由环境变量提供。 */
    public static class Wechat {
        private String appId = "";
        private String appSecret = "";
        private String apiBase = "https://api.weixin.qq.com";

        public String getApiBase() {
            return apiBase;
        }

        public void setApiBase(String apiBase) {
            this.apiBase = apiBase;
        }

        public String getAppId() {
            return appId;
        }

        public void setAppId(String appId) {
            this.appId = appId;
        }

        public String getAppSecret() {
            return appSecret;
        }

        public void setAppSecret(String appSecret) {
            this.appSecret = appSecret;
        }
    }
}
