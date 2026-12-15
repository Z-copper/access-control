package com.campus.space.common;

import com.campus.space.config.JacksonConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 时间序列化约定测试：接口输出必须带 +08:00 偏移，且能被反向解析。
 */
class BeijingTimeJsonTest {

    private final ObjectMapper mapper = new JacksonConfig().campusObjectMapper();

    @Test
    @DisplayName("LocalDateTime 序列化为带 +08:00 偏移的 ISO 8601")
    void serializesWithOffset() throws Exception {
        String json = mapper.writeValueAsString(LocalDateTime.of(2026, 12, 15, 10, 0, 0));
        assertThat(json).isEqualTo("\"2026-12-15T10:00:00+08:00\"");
    }

    @Test
    @DisplayName("带偏移的输入按同一时刻换算为北京时间")
    void deserializesOffsetToBeijing() throws Exception {
        LocalDateTime value = mapper.readValue("\"2026-12-15T02:00:00Z\"", LocalDateTime.class);
        assertThat(value).isEqualTo(LocalDateTime.of(2026, 12, 15, 10, 0, 0));
    }

    @Test
    @DisplayName("缺偏移的输入按北京时间解释")
    void deserializesLocalAsBeijing() throws Exception {
        LocalDateTime value = mapper.readValue("\"2026-12-15T10:00:00\"", LocalDateTime.class);
        assertThat(value).isEqualTo(LocalDateTime.of(2026, 12, 15, 10, 0, 0));
    }

    @Test
    @DisplayName("LocalDate 输出 yyyy-MM-dd")
    void serializesDate() throws Exception {
        assertThat(mapper.writeValueAsString(LocalDate.of(2026, 12, 15))).isEqualTo("\"2026-12-15\"");
    }
}
