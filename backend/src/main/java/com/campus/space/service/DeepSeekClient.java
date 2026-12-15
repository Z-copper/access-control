package com.campus.space.service;

import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import com.campus.space.config.CampusProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DeepSeek 聊天模型客户端：密钥只从环境变量配置读取，不记录密钥、提问内容或响应原文。
 * 调用失败/超时/返回为空统一抛出依赖不可用异常，由上层降级或返回明确错误。
 */
@Component
public class DeepSeekClient {

    private static final Logger log = LoggerFactory.getLogger(DeepSeekClient.class);

    private final CampusProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public DeepSeekClient(CampusProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public String complete(String systemPrompt, String userPrompt) {
        String apiKey = properties.getDeepseek().getApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE, "AI 服务未配置（DEEPSEEK_API_KEY）");
        }
        String base = properties.getDeepseek().getBaseUrl();
        if (base == null || base.isBlank()) {
            base = "https://api.deepseek.com";
        }
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        int timeoutSeconds = properties.getDeepseek().getTimeoutSeconds();
        if (timeoutSeconds <= 0) {
            timeoutSeconds = 20;
        }
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", properties.getDeepseek().getModel());
            List<Map<String, String>> messages = new ArrayList<>();
            Map<String, String> system = new LinkedHashMap<>();
            system.put("role", "system");
            system.put("content", systemPrompt);
            Map<String, String> user = new LinkedHashMap<>();
            user.put("role", "user");
            user.put("content", userPrompt);
            messages.add(system);
            messages.add(user);
            body.put("messages", messages);
            body.put("temperature", 0.2);
            body.put("stream", false);
            HttpRequest request = HttpRequest.newBuilder(URI.create(base + "/chat/completions"))
                    .timeout(Duration.ofSeconds(timeoutSeconds))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body),
                            StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> response = http.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                log.warn("DeepSeek 返回 HTTP {}", response.statusCode());
                throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE, "AI 服务暂不可用，请稍后重试");
            }
            JsonNode node = objectMapper.readTree(response.body());
            String content = node.path("choices").path(0).path("message").path("content").asText("");
            if (content.isBlank()) {
                throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE, "AI 服务返回内容为空");
            }
            return content;
        } catch (BusinessException ex) {
            throw ex;
        } catch (HttpTimeoutException ex) {
            log.warn("DeepSeek 请求超时");
            throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE, "AI 服务响应超时，请稍后重试");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE, "AI 服务调用被中断，请稍后重试");
        } catch (Exception ex) {
            log.warn("DeepSeek 调用失败: {}", ex.getClass().getSimpleName());
            throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE, "AI 服务暂不可用，请稍后重试");
        }
    }
}
