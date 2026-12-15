-- 第四阶段增补草案：仅供全新隔离数据库验证；先执行第三阶段建表脚本。
-- 不创建、选择或清除数据库，不对现有数据库执行；无需实际密钥。
CREATE TABLE api_idempotency (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    actor_type VARCHAR(16) COLLATE utf8mb4_bin NOT NULL,
    actor_id VARCHAR(64) COLLATE utf8mb4_bin NOT NULL,
    operation VARCHAR(100) COLLATE utf8mb4_bin NOT NULL,
    idempotency_key VARCHAR(64) COLLATE utf8mb4_bin NOT NULL,
    request_fingerprint BINARY(32) NOT NULL COMMENT 'HMAC摘要，不得使用密码明文或普通散列',
    fingerprint_key_version INT UNSIGNED NOT NULL,
    state VARCHAR(16) NOT NULL,
    result_type VARCHAR(32) DEFAULT NULL,
    result_id VARCHAR(64) DEFAULT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    retain_until DATETIME(3) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_api_idempotency_actor (actor_type, actor_id, operation, idempotency_key),
    KEY idx_api_idempotency_retention (retain_until),
    CONSTRAINT ck_api_idempotency_state CHECK (state IN ('IN_PROGRESS', 'COMPLETED')),
    CONSTRAINT ck_api_idempotency_retention CHECK (retain_until > created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='业务请求幂等，不存敏感响应';

CREATE TABLE service_epoch (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    instance_token VARCHAR(64) COLLATE utf8mb4_bin NOT NULL,
    status VARCHAR(16) NOT NULL,
    started_at DATETIME(3) NOT NULL,
    last_healthy_at DATETIME(3) NOT NULL,
    closed_at DATETIME(3) DEFAULT NULL,
    active_singleton TINYINT UNSIGNED GENERATED ALWAYS AS
        (CASE WHEN status IN ('RUNNING', 'RECONCILING') THEN 1 ELSE NULL END) STORED,
    PRIMARY KEY (id),
    UNIQUE KEY uk_service_epoch_token (instance_token),
    UNIQUE KEY uk_service_epoch_active (active_singleton),
    CONSTRAINT ck_service_epoch_status CHECK (status IN ('RUNNING', 'RECONCILING', 'CLOSED')),
    CONSTRAINT ck_service_epoch_times CHECK (last_healthy_at >= started_at AND
        (closed_at IS NULL OR closed_at >= started_at)),
    CONSTRAINT ck_service_epoch_closed CHECK
        ((status = 'CLOSED' AND closed_at IS NOT NULL) OR (status <> 'CLOSED' AND closed_at IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='单实例轮次，仅为恢复方案的一部分';

CREATE TABLE wechat_binding_ticket (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    ticket_hash BINARY(32) NOT NULL COMMENT '随机票据摘要，不存票据明文',
    app_id VARCHAR(64) COLLATE utf8mb4_bin NOT NULL,
    open_id VARCHAR(128) COLLATE utf8mb4_bin NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    expires_at DATETIME(3) NOT NULL,
    consumed_at DATETIME(3) DEFAULT NULL,
    consumed_by BIGINT UNSIGNED DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_wechat_ticket_hash (ticket_hash),
    KEY idx_wechat_ticket_expiry (expires_at),
    KEY idx_wechat_ticket_user (consumed_by),
    CONSTRAINT fk_wechat_ticket_user FOREIGN KEY (consumed_by) REFERENCES sys_user (id),
    CONSTRAINT ck_wechat_ticket_expiry CHECK (expires_at > created_at),
    CONSTRAINT ck_wechat_ticket_consumption CHECK
        ((consumed_at IS NULL AND consumed_by IS NULL) OR
         (consumed_at IS NOT NULL AND consumed_by IS NOT NULL AND consumed_at >= created_at AND consumed_at < expires_at))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='短期绑定票据，不存微信code或票据明文';

ALTER TABLE access_request
    ADD COLUMN request_fingerprint BINARY(32) DEFAULT NULL COMMENT '验证请求HMAC，不存密码',
    ADD COLUMN fingerprint_key_version INT UNSIGNED DEFAULT NULL COMMENT 'HMAC密钥版本',
    ADD CONSTRAINT ck_access_fingerprint_pair CHECK
        ((request_fingerprint IS NULL AND fingerprint_key_version IS NULL) OR
         (request_fingerprint IS NOT NULL AND fingerprint_key_version IS NOT NULL));


-- 回执接收箱：首个可信受理时刻和结果在短事务内持久化；重试不得覆盖首次结果。
CREATE TABLE access_receipt_inbox (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    access_request_id BIGINT UNSIGNED NOT NULL,
    epoch_id BIGINT UNSIGNED NOT NULL,
    admitted_at DATETIME(3) NOT NULL COMMENT '服务端顺序门记录的可信受理时刻',
    result VARCHAR(16) NOT NULL,
    processing_status VARCHAR(16) NOT NULL DEFAULT 'RECEIVED',
    rejection_reason VARCHAR(64) DEFAULT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_receipt_inbox_request (access_request_id),
    KEY idx_receipt_inbox_status_time (processing_status, admitted_at),
    KEY idx_receipt_inbox_epoch (epoch_id),
    CONSTRAINT fk_receipt_inbox_request FOREIGN KEY (access_request_id) REFERENCES access_request (id),
    CONSTRAINT fk_receipt_inbox_epoch FOREIGN KEY (epoch_id) REFERENCES service_epoch (id),
    CONSTRAINT ck_receipt_inbox_result CHECK (result IN ('SUCCESS', 'FAILED')),
    CONSTRAINT ck_receipt_inbox_status CHECK (processing_status IN ('RECEIVED', 'APPLIED', 'REVIEW', 'REJECTED')),
    CONSTRAINT ck_receipt_inbox_rejection CHECK (processing_status <> 'REJECTED' OR rejection_reason IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='回执持久接收箱，不存设备凭据';

-- 各种门锁状态调整均记录原因；故障详情另存lock_incident。
CREATE TABLE lock_status_history (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    device_id BIGINT UNSIGNED NOT NULL,
    room_id BIGINT UNSIGNED DEFAULT NULL COMMENT '状态变更时的房间快照',
    previous_status VARCHAR(16) NOT NULL,
    new_status VARCHAR(16) NOT NULL,
    operator_id BIGINT UNSIGNED NOT NULL,
    reason VARCHAR(500) NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_lock_status_device_time (device_id, created_at),
    KEY idx_lock_status_room_time (room_id, created_at),
    KEY idx_lock_status_operator (operator_id),
    CONSTRAINT fk_lock_status_device FOREIGN KEY (device_id) REFERENCES door_lock (id),
    CONSTRAINT fk_lock_status_room FOREIGN KEY (room_id) REFERENCES room (id),
    CONSTRAINT fk_lock_status_operator FOREIGN KEY (operator_id) REFERENCES sys_user (id),
    CONSTRAINT ck_lock_status_previous CHECK (previous_status IN ('NORMAL', 'FAULT', 'OFFLINE', 'DISABLED')),
    CONSTRAINT ck_lock_status_new CHECK (new_status IN ('NORMAL', 'FAULT', 'OFFLINE', 'DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='门锁状态变更审计';
