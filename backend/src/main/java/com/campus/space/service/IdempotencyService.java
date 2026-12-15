package com.campus.space.service;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import com.campus.space.config.CampusProperties;
import com.campus.space.mapper.ApiIdempotencyMapper;
import com.campus.space.pojo.ApiIdempotency;
import com.campus.space.security.CurrentUser;
import com.campus.space.security.LoginUser;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.regex.Pattern;

/**
 * 业务写请求幂等：同一用户、同一操作、同一 Idempotency-Key 只执行一次；
 * 指纹为“规范化请求体 + 操作”的 HMAC-SHA256，保存在 api_idempotency（不保存响应或敏感数据）。
 * 失败的业务事务会整体回滚，幂等记录也随之回滚（失败不缓存，重试可重新执行）。
 */
@Component
public class IdempotencyService {

    private static final Pattern KEY_PATTERN = Pattern.compile("\\A[\\x21-\\x7E]{16,64}\\z");

    private final ApiIdempotencyMapper mapper;
    private final ObjectMapper objectMapper;
    private final byte[] hmacKey;

    public IdempotencyService(ApiIdempotencyMapper mapper, ObjectMapper objectMapper,
                              CampusProperties properties) {
        this.mapper = mapper;
        this.objectMapper = objectMapper;
        String secret = properties.getPassword().getSecret();
        if (secret == null || secret.isBlank()) {
            secret = properties.getJwt().getSecret();
        }
        this.hmacKey = (secret == null || secret.isBlank()) ? null : secret.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * 开始一个幂等写操作。
     *
     * @return null 表示新建成功、调用方应继续执行真实业务；非 null 表示这是已完成的重复请求，
     *         调用方应按存在的记录重放结果
     */
    public ApiIdempotency begin(String operation, String key, Object payload) {
        if (key == null || !KEY_PATTERN.matcher(key).matches()) {
            throw new BusinessException(ErrorCode.VALIDATION_ERROR,
                    "缺少或非法的 Idempotency-Key：需 16—64 个 ASCII 可见字符");
        }
        if (hmacKey == null) {
            throw new BusinessException(ErrorCode.DEPENDENCY_UNAVAILABLE,
                    "请求指纹密钥未配置（PASSWORD_DERIVE_SECRET 或 JWT_SECRET）");
        }
        LoginUser current = CurrentUser.get();
        String actorId = String.valueOf(current.getUserId());
        byte[] fingerprint = fingerprint(operation, payload);
        LocalDateTime now = LocalDateTime.now();
        ApiIdempotency row = new ApiIdempotency();
        row.setActorType("USER");
        row.setActorId(actorId);
        row.setOperation(operation);
        row.setIdempotencyKey(key);
        row.setRequestFingerprint(fingerprint);
        row.setFingerprintKeyVersion(1);
        row.setState("IN_PROGRESS");
        row.setCreatedAt(now);
        row.setUpdatedAt(now);
        row.setRetainUntil(now.plusDays(7));
        try {
            mapper.insert(row);
            return null;
        } catch (DuplicateKeyException ex) {
            ApiIdempotency existing = mapper.selectForUpdate("USER", actorId, operation, key);
            if (existing == null) {
                throw new BusinessException(ErrorCode.CONFLICT, "幂等键正在并发处理，请重试");
            }
            if (!Arrays.equals(existing.getRequestFingerprint(), fingerprint)) {
                throw new BusinessException(ErrorCode.CONFLICT, "同一 Idempotency-Key 对应了不同的请求内容");
            }
            if (!"COMPLETED".equals(existing.getState())) {
                throw new BusinessException(ErrorCode.CONFLICT, "相同请求正在处理中，请稍后重试");
            }
            return existing;
        }
    }

    /** 业务成功后，把幂等记录标记为完成并保存结果标识。 */
    public void complete(LoginUser current, String operation, String key, String resultType, String resultId) {
        mapper.update(null, new UpdateWrapper<ApiIdempotency>()
                .eq("actor_type", "USER")
                .eq("actor_id", String.valueOf(current.getUserId()))
                .eq("operation", operation)
                .eq("idempotency_key", key)
                .set("state", "COMPLETED")
                .set("result_type", resultType)
                .set("result_id", resultId)
                .set("updated_at", LocalDateTime.now()));
    }

    private byte[] fingerprint(String operation, Object payload) {
        try {
            String canonical = objectMapper.writeValueAsString(payload);
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(hmacKey, "HmacSHA256"));
            return mac.doFinal((operation + "|" + canonical).getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw new IllegalStateException("请求指纹计算失败", ex);
        }
    }
}
