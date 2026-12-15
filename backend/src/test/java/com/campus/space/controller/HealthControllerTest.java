package com.campus.space.controller;

import com.campus.space.common.GlobalExceptionHandler;
import com.campus.space.config.JacksonConfig;
import com.campus.space.service.SystemService;
import com.campus.space.vo.DbHealthVo;
import com.campus.space.vo.HealthVo;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 健康检查接口的独立测试：不依赖 Spring 上下文与数据库，可在无库环境执行。
 */
class HealthControllerTest {

    private SystemService systemService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        systemService = mock(SystemService.class);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new HealthController(systemService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setMessageConverters(new MappingJackson2HttpMessageConverter(
                        new JacksonConfig().campusObjectMapper()))
                .addFilters(new com.campus.space.common.TraceIdFilter())
                .build();
    }

    @Test
    @DisplayName("健康检查返回 code=1、统一结构与带偏移的服务端时间")
    void healthReturnsSuccess() throws Exception {
        when(systemService.health()).thenReturn(
                new HealthVo("UP", "campus-space", "0.5.0",
                        LocalDateTime.of(2026, 12, 14, 10, 0, 0), "local", "17.0.12"));

        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.msg").value("success"))
                .andExpect(jsonPath("$.data.status").value("UP"))
                .andExpect(jsonPath("$.data.serverTime").value("2026-12-14T10:00:00+08:00"));
    }

    @Test
    @DisplayName("数据库不可用时返回 connected=false 与可读原因，不泄露凭证")
    void databaseFailureIsReadable() throws Exception {
        when(systemService.databaseHealth()).thenReturn(new DbHealthVo(false, null, null, null, 0,
                LocalDateTime.of(2026, 12, 14, 10, 0, 0), 12L,
                "数据库不可用（SQLState 08S01），请检查数据库是否已启动、连接配置是否正确"));

        mockMvc.perform(get("/api/health/db"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(1))
                .andExpect(jsonPath("$.data.connected").value(false))
                .andExpect(jsonPath("$.data.message",
                        Matchers.containsString("数据库不可用")));
    }

    @Test
    @DisplayName("响应头回传 X-Trace-Id（由过滤器写入）")
    void traceIdHeaderPresent() throws Exception {
        when(systemService.health()).thenReturn(
                new HealthVo("UP", "campus-space", "0.5.0", LocalDateTime.now(), "local", "17.0.12"));

        mockMvc.perform(get("/api/health").header("X-Trace-Id", "trace-test-0001"))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Trace-Id"));
    }
}
