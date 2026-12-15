package com.campus.space.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.campus.space.common.BusinessException;
import com.campus.space.common.ErrorCode;
import com.campus.space.mapper.DoorLockMapper;
import com.campus.space.pojo.DoorLock;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * 设备身份认证：读取请求头 X-Device-Code 与 X-Device-Credential，
 * 与 door_lock.credential_hash（SHA-256 摘要）比对。数据库不保存凭证明文。
 */
@Service
public class DeviceCredentialService {

    private final DoorLockMapper doorLockMapper;

    public DeviceCredentialService(DoorLockMapper doorLockMapper) {
        this.doorLockMapper = doorLockMapper;
    }

    public DoorLock authenticate(String deviceCode, String credential) {
        if (deviceCode == null || deviceCode.isBlank() || credential == null || credential.isBlank()) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED, "缺少设备凭证");
        }
        DoorLock lock = doorLockMapper.selectOne(
                new QueryWrapper<DoorLock>().eq("device_code", deviceCode.trim()));
        if (lock == null || lock.getCredentialHash() == null || lock.getCredentialHash().length == 0) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED, "设备认证失败");
        }
        byte[] actual;
        try {
            actual = MessageDigest.getInstance("SHA-256").digest(credential.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
        if (!MessageDigest.isEqual(actual, lock.getCredentialHash())) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED, "设备认证失败");
        }
        return lock;
    }
}
