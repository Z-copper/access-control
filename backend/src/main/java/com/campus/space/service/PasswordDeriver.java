package com.campus.space.service;

import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import com.campus.space.config.CampusProperties;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

/**
 * 开门密码派生：服务端密钥（PASSWORD_DERIVE_SECRET）+ 预约编号 + 密码版本 做 HMAC-SHA256，
 * 取前 3 字节映射为 6 位数字字符串（保留前导零）。数据库只保存版本号，不保存密码。
 */
@Component
public class PasswordDeriver {

    private final byte[] secret;

    public PasswordDeriver(CampusProperties properties) {
        String value = properties.getPassword().getSecret();
        this.secret = (value == null || value.isBlank()) ? null : value.getBytes(StandardCharsets.UTF_8);
    }

    public String derive(Long reservationId, int passwordVersion) {
        if (secret == null) {
            throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE,
                    "开门密码密钥未配置（PASSWORD_DERIVE_SECRET），无法派发密码");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            byte[] digest = mac.doFinal((reservationId + ":" + passwordVersion).getBytes(StandardCharsets.UTF_8));
            int number = ((digest[0] & 0xFF) << 16) | ((digest[1] & 0xFF) << 8) | (digest[2] & 0xFF);
            return String.format("%06d", number % 1_000_000);
        } catch (Exception ex) {
            throw new IllegalStateException("密码派生失败", ex);
        }
    }

    /** 重置时寻找一个与旧密码不同的新版本号。 */
    public int nextDifferentVersion(Long reservationId, int currentVersion) {
        String oldPassword = derive(reservationId, currentVersion);
        for (int next = currentVersion + 1; next < currentVersion + 100; next++) {
            if (!derive(reservationId, next).equals(oldPassword)) {
                return next;
            }
        }
        throw new IllegalStateException("无法生成与旧密码不同的新密码");
    }
}
