package com.campus.space.service;

import com.campus.space.common.BusinessException;
import com.campus.space.config.CampusProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 开门密码派生单元测试（不依赖数据库）。 */
class PasswordDeriverTest {

    private PasswordDeriver deriver(String secret) {
        CampusProperties properties = new CampusProperties();
        properties.getPassword().setSecret(secret);
        return new PasswordDeriver(properties);
    }

    @Test
    @DisplayName("派生的密码为 6 位数字字符串，且版本变化后结果不同")
    void derivesSixDigitPassword() {
        PasswordDeriver deriver = deriver("unit-test-password-derive-secret-0123456789");
        String first = deriver.derive(1001L, 0);
        assertThat(first).matches("\\d{6}");
        assertThat(first).isEqualTo(deriver.derive(1001L, 0));

        int next = deriver.nextDifferentVersion(1001L, 0);
        assertThat(next).isGreaterThan(0);
        assertThat(deriver.derive(1001L, next)).isNotEqualTo(first);
    }

    @Test
    @DisplayName("未配置密钥时给出明确错误")
    void missingSecretFailsClearly() {
        PasswordDeriver deriver = deriver("");
        assertThatThrownBy(() -> deriver.derive(1L, 0))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("PASSWORD_DERIVE_SECRET");
    }
}
