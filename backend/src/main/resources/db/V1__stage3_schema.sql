-- 校园空间预约与门禁管理系统：MySQL 8.0.16及以上（实测8.0.41）建表草稿
-- 只供审阅和隔离环境测试。执行前必须显式选择新建的空测试数据库；不创建或选择数据库。
-- 不包含 DROP、TRUNCATE、自动清库、账号密码、设备凭证或 API KEY。
-- DATETIME(3) 采用北京时间；应用时区与数据库会话时区统一为 +08:00。
-- 建表约束不能单独防止时间区间重叠；必须配合数据库设计文档中的事务和全局锁顺序。

CREATE TABLE sys_role (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    role_code VARCHAR(32) NOT NULL,
    role_name VARCHAR(64) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ENABLED',
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_role_code (role_code),
    CONSTRAINT ck_sys_role_status CHECK (status IN ('ENABLED', 'DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='角色';

CREATE TABLE sys_user (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    username VARCHAR(64) NOT NULL,
    student_number VARCHAR(64) DEFAULT NULL,
    password_hash VARCHAR(255) NOT NULL COMMENT '登录密码哈希，禁止明文',
    display_name VARCHAR(64) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ENABLED',
    token_version BIGINT UNSIGNED NOT NULL DEFAULT 0,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_sys_user_username (username),
    UNIQUE KEY uk_sys_user_student_number (student_number),
    CONSTRAINT ck_sys_user_status CHECK (status IN ('ENABLED', 'DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户';

CREATE TABLE sys_user_role (
    user_id BIGINT UNSIGNED NOT NULL,
    role_id BIGINT UNSIGNED NOT NULL,
    PRIMARY KEY (user_id, role_id),
    KEY idx_sys_user_role_role (role_id),
    CONSTRAINT fk_user_role_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT fk_user_role_role FOREIGN KEY (role_id) REFERENCES sys_role (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户角色关联';

CREATE TABLE building (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    building_code VARCHAR(32) NOT NULL,
    building_name VARCHAR(100) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ENABLED',
    PRIMARY KEY (id),
    UNIQUE KEY uk_building_code (building_code),
    CONSTRAINT ck_building_status CHECK (status IN ('ENABLED', 'DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='楼栋';

CREATE TABLE admin_building (
    user_id BIGINT UNSIGNED NOT NULL,
    building_id BIGINT UNSIGNED NOT NULL,
    PRIMARY KEY (user_id, building_id),
    KEY idx_admin_building_building (building_id),
    CONSTRAINT fk_admin_building_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT fk_admin_building_building FOREIGN KEY (building_id) REFERENCES building (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='管理员楼栋范围';

CREATE TABLE room_type (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    type_code VARCHAR(32) NOT NULL,
    type_name VARCHAR(64) NOT NULL,
    requires_approval TINYINT UNSIGNED NOT NULL,
    max_duration_minutes SMALLINT UNSIGNED NOT NULL,
    slot_minutes SMALLINT UNSIGNED NOT NULL,
    max_advance_days SMALLINT UNSIGNED NOT NULL,
    daily_limit SMALLINT UNSIGNED DEFAULT NULL COMMENT 'NULL表示不设置上限',
    cancel_before_minutes INT UNSIGNED NOT NULL,
    password_early_minutes SMALLINT UNSIGNED NOT NULL,
    checkin_deadline_minutes SMALLINT UNSIGNED NOT NULL,
    receipt_ttl_seconds SMALLINT UNSIGNED NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_room_type_code (type_code),
    CONSTRAINT ck_room_type_approval CHECK (requires_approval IN (0, 1)),
    CONSTRAINT ck_room_type_durations CHECK (max_duration_minutes > 0 AND slot_minutes > 0 AND receipt_ttl_seconds > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='房间类型及默认规则';

CREATE TABLE room (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    building_id BIGINT UNSIGNED NOT NULL,
    room_type_id BIGINT UNSIGNED NOT NULL,
    room_code VARCHAR(32) NOT NULL,
    room_name VARCHAR(100) NOT NULL,
    capacity SMALLINT UNSIGNED NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'OPEN',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_room_building_code (building_id, room_code),
    KEY idx_room_type_status (room_type_id, status),
    CONSTRAINT fk_room_building FOREIGN KEY (building_id) REFERENCES building (id),
    CONSTRAINT fk_room_type FOREIGN KEY (room_type_id) REFERENCES room_type (id),
    CONSTRAINT ck_room_capacity CHECK (capacity > 0),
    CONSTRAINT ck_room_status CHECK (status IN ('OPEN', 'CLOSED', 'MAINTENANCE'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='房间';

CREATE TABLE door_lock (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    device_code VARCHAR(64) COLLATE utf8mb4_bin NOT NULL,
    room_id BIGINT UNSIGNED DEFAULT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'DISABLED',
    credential_hash VARBINARY(255) DEFAULT NULL COMMENT '设备凭证摘要，不保存明文',
    credential_version INT UNSIGNED NOT NULL DEFAULT 0,
    failed_password_count SMALLINT UNSIGNED NOT NULL DEFAULT 0,
    locked_until DATETIME(3) DEFAULT NULL,
    last_seen_at DATETIME(3) DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_door_lock_device_code (device_code),
    UNIQUE KEY uk_door_lock_room (room_id),
    CONSTRAINT fk_door_lock_room FOREIGN KEY (room_id) REFERENCES room (id),
    CONSTRAINT ck_door_lock_status CHECK (status IN ('NORMAL', 'FAULT', 'OFFLINE', 'DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='假设门锁及当前绑定';

CREATE TABLE room_open_rule (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    room_id BIGINT UNSIGNED NOT NULL,
    weekday TINYINT UNSIGNED NOT NULL COMMENT '1至7代表周一至周日',
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ENABLED',
    PRIMARY KEY (id),
    UNIQUE KEY uk_open_rule_start (room_id, weekday, start_time),
    CONSTRAINT fk_open_rule_room FOREIGN KEY (room_id) REFERENCES room (id),
    CONSTRAINT ck_open_rule_weekday CHECK (weekday BETWEEN 1 AND 7),
    CONSTRAINT ck_open_rule_time CHECK (start_time >= '00:00:00' AND start_time < '24:00:00'
        AND end_time > start_time AND end_time <= '24:00:00'),
    CONSTRAINT ck_open_rule_status CHECK (status IN ('ENABLED', 'DISABLED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='房间周期开放规则';

CREATE TABLE room_exception (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    room_id BIGINT UNSIGNED NOT NULL,
    start_at DATETIME(3) NOT NULL,
    end_at DATETIME(3) NOT NULL,
    exception_type VARCHAR(16) NOT NULL COMMENT 'OPEN或CLOSED',
    reason VARCHAR(255) DEFAULT NULL,
    created_by BIGINT UNSIGNED NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE生效，REVOKED撤销',
    revoked_at DATETIME(3) DEFAULT NULL,
    revoked_by BIGINT UNSIGNED DEFAULT NULL,
    revoke_reason VARCHAR(500) DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_room_exception_interval (room_id, start_at, end_at),
    KEY idx_room_exception_actor (created_by),
    CONSTRAINT fk_room_exception_revoker FOREIGN KEY (revoked_by) REFERENCES sys_user (id),
    CONSTRAINT ck_room_exception_status CHECK (status IN ('ACTIVE', 'REVOKED')),
    CONSTRAINT ck_room_exception_revoked CHECK (status <> 'REVOKED' OR (revoked_at IS NOT NULL AND revoked_by IS NOT NULL AND revoke_reason IS NOT NULL)),
    CONSTRAINT fk_room_exception_room FOREIGN KEY (room_id) REFERENCES room (id),
    CONSTRAINT fk_room_exception_actor FOREIGN KEY (created_by) REFERENCES sys_user (id),
    CONSTRAINT ck_room_exception_type CHECK (exception_type IN ('OPEN', 'CLOSED')),
    CONSTRAINT ck_room_exception_time CHECK (end_at > start_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='房间开放例外';

CREATE TABLE group_application (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    applicant_id BIGINT UNSIGNED NOT NULL,
    room_id BIGINT UNSIGNED NOT NULL,
    group_name VARCHAR(100) NOT NULL,
    event_name VARCHAR(120) NOT NULL,
    expected_people SMALLINT UNSIGNED NOT NULL,
    start_at DATETIME(3) NOT NULL,
    end_at DATETIME(3) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    reviewer_id BIGINT UNSIGNED DEFAULT NULL,
    review_comment VARCHAR(500) DEFAULT NULL,
    reviewed_at DATETIME(3) DEFAULT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    withdrawn_at DATETIME(3) DEFAULT NULL COMMENT '撤回时间',
    withdrawn_by BIGINT UNSIGNED DEFAULT NULL COMMENT '撤回操作人',
    cancelled_at DATETIME(3) DEFAULT NULL COMMENT '取消时间',
    cancelled_by BIGINT UNSIGNED DEFAULT NULL COMMENT '取消操作人',
    PRIMARY KEY (id),
    KEY idx_group_room_status_start (room_id, status, start_at),
    KEY idx_group_applicant_created (applicant_id, created_at),
    KEY idx_group_applicant_usage (applicant_id, start_at, status),
    KEY idx_group_reviewer (reviewer_id),
    CONSTRAINT fk_group_applicant FOREIGN KEY (applicant_id) REFERENCES sys_user (id),
    CONSTRAINT fk_group_withdrawer FOREIGN KEY (withdrawn_by) REFERENCES sys_user (id),
    CONSTRAINT fk_group_canceller FOREIGN KEY (cancelled_by) REFERENCES sys_user (id),
    CONSTRAINT fk_group_room FOREIGN KEY (room_id) REFERENCES room (id),
    CONSTRAINT fk_group_reviewer FOREIGN KEY (reviewer_id) REFERENCES sys_user (id),
    CONSTRAINT ck_group_people CHECK (expected_people > 0),
    CONSTRAINT ck_group_time CHECK (end_at > start_at),
    CONSTRAINT ck_group_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'WITHDRAWN', 'CANCELLED', 'COMPLETED')),
    CONSTRAINT ck_group_withdrawn CHECK (status <> 'WITHDRAWN' OR (withdrawn_at IS NOT NULL AND withdrawn_by IS NOT NULL)),
    CONSTRAINT ck_group_cancelled CHECK (status <> 'CANCELLED' OR (cancelled_at IS NOT NULL AND cancelled_by IS NOT NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='活动室申请';

CREATE TABLE reservation (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    reservation_code VARCHAR(64) NOT NULL,
    user_id BIGINT UNSIGNED NOT NULL,
    room_id BIGINT UNSIGNED NOT NULL,
    room_type_id BIGINT UNSIGNED NOT NULL COMMENT '预约创建时房间类型快照',
    group_application_id BIGINT UNSIGNED DEFAULT NULL,
    start_at DATETIME(3) NOT NULL,
    planned_end_at DATETIME(3) NOT NULL,
    occupancy_end_at DATETIME(3) NOT NULL COMMENT '实际占用边界，可能晚于真实结束',
    actual_end_at DATETIME(3) DEFAULT NULL,
    first_opened_at DATETIME(3) DEFAULT NULL,
    cancelled_at DATETIME(3) DEFAULT NULL,
    cancelled_by BIGINT UNSIGNED DEFAULT NULL,
    cancellation_reason VARCHAR(500) DEFAULT NULL,
    password_version INT UNSIGNED NOT NULL DEFAULT 0,
    password_key_id VARCHAR(64) NOT NULL COMMENT '服务端密码密钥标识，非密钥',
    cancel_deadline_at DATETIME(3) NOT NULL,
    password_valid_from DATETIME(3) NOT NULL,
    checkin_deadline_at DATETIME(3) NOT NULL,
    receipt_ttl_seconds SMALLINT UNSIGNED NOT NULL,
    slot_minutes SMALLINT UNSIGNED NOT NULL,
    rules_snapshot JSON NOT NULL COMMENT '仅存规则，不存密钥及密码',
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_reservation_code (reservation_code),
    UNIQUE KEY uk_reservation_group_application (group_application_id),
    KEY idx_reservation_room_start (room_id, start_at, occupancy_end_at),
    KEY idx_reservation_user_start (user_id, start_at, status),
    KEY idx_reservation_user_type_day (user_id, room_type_id, start_at, status),
    KEY idx_reservation_status_deadline (status, checkin_deadline_at),
    KEY idx_reservation_cancel_actor (cancelled_by),
    CONSTRAINT fk_reservation_cancel_actor FOREIGN KEY (cancelled_by) REFERENCES sys_user (id),
    CONSTRAINT fk_reservation_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT fk_reservation_room FOREIGN KEY (room_id) REFERENCES room (id),
    CONSTRAINT fk_reservation_type FOREIGN KEY (room_type_id) REFERENCES room_type (id),
    CONSTRAINT fk_reservation_group FOREIGN KEY (group_application_id) REFERENCES group_application (id),
    CONSTRAINT ck_reservation_times CHECK (planned_end_at > start_at AND occupancy_end_at >= start_at AND occupancy_end_at <= planned_end_at),
    CONSTRAINT ck_reservation_limits CHECK (slot_minutes > 0 AND receipt_ttl_seconds > 0),
    CONSTRAINT ck_reservation_status CHECK (status IN ('PENDING', 'IN_USE', 'COMPLETED', 'CANCELLED', 'NO_SHOW', 'REVIEW')),
    CONSTRAINT ck_reservation_cancel CHECK (status <> 'CANCELLED' OR (cancelled_at IS NOT NULL AND cancelled_by IS NOT NULL)),
    CONSTRAINT ck_reservation_actual CHECK (actual_end_at IS NULL OR (actual_end_at >= password_valid_from AND actual_end_at <= occupancy_end_at AND (first_opened_at IS NULL OR actual_end_at >= first_opened_at))),
    CONSTRAINT ck_reservation_inuse CHECK (status <> 'IN_USE' OR first_opened_at IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='预约与规则快照';

CREATE TABLE access_request (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    device_id BIGINT UNSIGNED NOT NULL,
    room_id BIGINT UNSIGNED NOT NULL COMMENT '验证时绑定的房间快照',
    external_request_id VARCHAR(64) COLLATE utf8mb4_bin NOT NULL,
    reservation_id BIGINT UNSIGNED DEFAULT NULL,
    verification_at DATETIME(3) NOT NULL,
    expires_at DATETIME(3) DEFAULT NULL,
    receipt_received_at DATETIME(3) DEFAULT NULL COMMENT '服务端可信接收时间，持久化与竞态规则需验证',
    completed_at DATETIME(3) DEFAULT NULL,
    status VARCHAR(16) NOT NULL,
    denial_reason VARCHAR(64) DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_access_device_request (device_id, external_request_id),
    KEY idx_access_reservation_status (reservation_id, status, expires_at),
    KEY idx_access_room_verification (room_id, verification_at),
    CONSTRAINT fk_access_device FOREIGN KEY (device_id) REFERENCES door_lock (id),
    CONSTRAINT fk_access_room FOREIGN KEY (room_id) REFERENCES room (id),
    CONSTRAINT fk_access_reservation FOREIGN KEY (reservation_id) REFERENCES reservation (id),
    CONSTRAINT ck_access_status CHECK (status IN ('DENIED', 'PENDING', 'SUCCEEDED', 'FAILED', 'EXPIRED', 'REVOKED', 'REVIEW')),
    CONSTRAINT ck_access_expiry CHECK (expires_at IS NULL OR expires_at > verification_at),
    CONSTRAINT ck_access_pending CHECK (status <> 'PENDING' OR (expires_at IS NOT NULL AND reservation_id IS NOT NULL)),
    CONSTRAINT ck_access_succeeded CHECK (status <> 'SUCCEEDED' OR receipt_received_at IS NOT NULL),
    CONSTRAINT ck_access_denied CHECK (status <> 'DENIED' OR denial_reason IS NOT NULL)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='设备验证和回执关联请求';

CREATE TABLE access_event (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    access_request_id BIGINT UNSIGNED NOT NULL,
    idempotency_key VARCHAR(96) COLLATE utf8mb4_bin NOT NULL COMMENT '由服务端生成的事件幂等键',
    event_type VARCHAR(32) NOT NULL,
    outcome VARCHAR(32) NOT NULL,
    reason_code VARCHAR(64) DEFAULT NULL,
    occurred_at DATETIME(3) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_access_event_idempotency (idempotency_key),
    KEY idx_access_event_request_time (access_request_id, occurred_at),
    CONSTRAINT fk_access_event_request FOREIGN KEY (access_request_id) REFERENCES access_request (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='门锁事件审计，不存密码';

CREATE TABLE violation_record (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    reservation_id BIGINT UNSIGNED NOT NULL,
    user_id BIGINT UNSIGNED NOT NULL,
    violation_type VARCHAR(32) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'ACTIVE',
    occurred_at DATETIME(3) NOT NULL,
    handled_by BIGINT UNSIGNED DEFAULT NULL,
    handled_at DATETIME(3) DEFAULT NULL,
    handling_reason VARCHAR(500) DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_violation_reservation_type (reservation_id, violation_type),
    KEY idx_violation_user_time (user_id, occurred_at),
    KEY idx_violation_handler (handled_by),
    CONSTRAINT fk_violation_reservation FOREIGN KEY (reservation_id) REFERENCES reservation (id),
    CONSTRAINT fk_violation_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT fk_violation_handler FOREIGN KEY (handled_by) REFERENCES sys_user (id),
    CONSTRAINT ck_violation_status CHECK (status IN ('ACTIVE', 'REVOKED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='违约记录，撤销保留历史';

CREATE TABLE notice_message (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    recipient_id BIGINT UNSIGNED NOT NULL,
    idempotency_key VARCHAR(96) COLLATE utf8mb4_bin NOT NULL COMMENT '按接收人和触发事件生成的通知幂等键',
    message_type VARCHAR(32) NOT NULL,
    reservation_id BIGINT UNSIGNED DEFAULT NULL,
    message_text VARCHAR(500) NOT NULL COMMENT '不得包含开门密码或设备凭证',
    read_at DATETIME(3) DEFAULT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_notice_idempotency (idempotency_key),
    KEY idx_notice_user_created (recipient_id, created_at),
    KEY idx_notice_reservation (reservation_id),
    CONSTRAINT fk_notice_user FOREIGN KEY (recipient_id) REFERENCES sys_user (id),
    CONSTRAINT fk_notice_reservation FOREIGN KEY (reservation_id) REFERENCES reservation (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='本人站内通知';

CREATE TABLE wechat_binding (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id BIGINT UNSIGNED NOT NULL,
    app_id VARCHAR(64) COLLATE utf8mb4_bin NOT NULL,
    open_id VARCHAR(128) COLLATE utf8mb4_bin NOT NULL,
    bound_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_wechat_user (user_id),
    UNIQUE KEY uk_wechat_app_openid (app_id, open_id),
    CONSTRAINT fk_wechat_user FOREIGN KEY (user_id) REFERENCES sys_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='当前有效微信绑定';

CREATE TABLE ai_reservation_draft (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id BIGINT UNSIGNED NOT NULL,
    room_type_id BIGINT UNSIGNED NOT NULL,
    selected_room_id BIGINT UNSIGNED DEFAULT NULL,
    desired_start_at DATETIME(3) NOT NULL,
    desired_end_at DATETIME(3) NOT NULL,
    candidates_json JSON NOT NULL COMMENT '只含候选房间和解释，不存密码或凭证',
    request_data JSON NOT NULL COMMENT '结构化申请参数，不存密钥、密码或完整对话',
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    expires_at DATETIME(3) NOT NULL,
    confirmed_reservation_id BIGINT UNSIGNED DEFAULT NULL,
    confirmed_group_application_id BIGINT UNSIGNED DEFAULT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_draft_reservation (confirmed_reservation_id),
    UNIQUE KEY uk_ai_draft_group_application (confirmed_group_application_id),
    KEY idx_ai_draft_user_status_expiry (user_id, status, expires_at),
    KEY idx_ai_draft_status_expiry (status, expires_at),
    KEY idx_ai_draft_type (room_type_id),
    KEY idx_ai_draft_room (selected_room_id),
    CONSTRAINT fk_ai_draft_user FOREIGN KEY (user_id) REFERENCES sys_user (id),
    CONSTRAINT fk_ai_draft_type FOREIGN KEY (room_type_id) REFERENCES room_type (id),
    CONSTRAINT fk_ai_draft_room FOREIGN KEY (selected_room_id) REFERENCES room (id),
    CONSTRAINT fk_ai_draft_reservation FOREIGN KEY (confirmed_reservation_id) REFERENCES reservation (id),
    CONSTRAINT fk_ai_draft_group FOREIGN KEY (confirmed_group_application_id) REFERENCES group_application (id),
    CONSTRAINT ck_ai_draft_times CHECK (desired_end_at > desired_start_at AND expires_at > created_at),
    CONSTRAINT ck_ai_draft_status CHECK (status IN ('PENDING', 'CONFIRMED', 'EXPIRED', 'CANCELLED')),
    CONSTRAINT ck_ai_draft_result CHECK (
        (status = 'CONFIRMED' AND
            ((confirmed_reservation_id IS NOT NULL AND confirmed_group_application_id IS NULL) OR
             (confirmed_reservation_id IS NULL AND confirmed_group_application_id IS NOT NULL))) OR
        (status <> 'CONFIRMED' AND confirmed_reservation_id IS NULL AND confirmed_group_application_id IS NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='AI预约草稿';

-- 退出当前设备时记录撤销标识；不保存完整令牌。
CREATE TABLE auth_token_revocation (
    jti VARCHAR(64) COLLATE utf8mb4_bin NOT NULL,
    user_id BIGINT UNSIGNED NOT NULL,
    expires_at DATETIME(3) NOT NULL,
    revoked_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (jti),
    KEY idx_token_revocation_user_expiry (user_id, expires_at),
    KEY idx_token_revocation_expiry (expires_at),
    CONSTRAINT fk_token_revocation_user FOREIGN KEY (user_id) REFERENCES sys_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='令牌撤销记录';

CREATE TABLE lock_incident (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    device_id BIGINT UNSIGNED NOT NULL,
    room_id BIGINT UNSIGNED NOT NULL COMMENT '故障发生时的房间快照',
    reported_by BIGINT UNSIGNED NOT NULL,
    occurred_at DATETIME(3) NOT NULL,
    ended_at DATETIME(3) DEFAULT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'OPEN',
    reason VARCHAR(500) NOT NULL,
    resolved_by BIGINT UNSIGNED DEFAULT NULL,
    resolution_note VARCHAR(500) DEFAULT NULL,
    PRIMARY KEY (id),
    KEY idx_lock_incident_room_time (room_id, occurred_at),
    KEY idx_lock_incident_device (device_id),
    KEY idx_lock_incident_reporter (reported_by),
    KEY idx_lock_incident_resolver (resolved_by),
    CONSTRAINT fk_incident_device FOREIGN KEY (device_id) REFERENCES door_lock (id),
    CONSTRAINT fk_incident_room FOREIGN KEY (room_id) REFERENCES room (id),
    CONSTRAINT fk_incident_reporter FOREIGN KEY (reported_by) REFERENCES sys_user (id),
    CONSTRAINT fk_incident_resolver FOREIGN KEY (resolved_by) REFERENCES sys_user (id),
    CONSTRAINT ck_incident_status CHECK (status IN ('OPEN', 'RESOLVED')),
    CONSTRAINT ck_incident_time CHECK (ended_at IS NULL OR ended_at >= occurred_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='门锁故障及处理记录';

CREATE TABLE password_reset_record (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    reservation_id BIGINT UNSIGNED NOT NULL,
    operator_id BIGINT UNSIGNED NOT NULL,
    new_password_version INT UNSIGNED NOT NULL,
    reason VARCHAR(500) NOT NULL,
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_password_reset_version (reservation_id, new_password_version),
    KEY idx_password_reset_actor_time (operator_id, created_at),
    CONSTRAINT fk_password_reset_reservation FOREIGN KEY (reservation_id) REFERENCES reservation (id),
    CONSTRAINT fk_password_reset_actor FOREIGN KEY (operator_id) REFERENCES sys_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='密码重置审计，不存密码';

-- 校园统一休息时间作为全局业务规则，由服务端在查询、申请和审核时共同校验。
CREATE TABLE campus_operating_policy (
    id TINYINT UNSIGNED NOT NULL DEFAULT 1,
    rest_start TIME NOT NULL COMMENT '每日休息开始时间，含',
    rest_end TIME NOT NULL COMMENT '次日休息结束时间，不含',
    policy_version BIGINT UNSIGNED NOT NULL DEFAULT 1,
    updated_by BIGINT UNSIGNED DEFAULT NULL,
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3) ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_campus_policy_updater (updated_by),
    CONSTRAINT fk_campus_policy_updater FOREIGN KEY (updated_by) REFERENCES sys_user (id),
    CONSTRAINT ck_campus_policy_singleton CHECK (id = 1),
    CONSTRAINT ck_campus_policy_rest_time CHECK (
        rest_start >= '00:00:00' AND rest_start < '24:00:00' AND
        rest_end >= '00:00:00' AND rest_end < '24:00:00' AND rest_start > rest_end
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='校园统一休息时间规则';

-- 系统故障无法确认回执时转人工核实，不自动产生未到场违约。
CREATE TABLE reservation_review (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    reservation_id BIGINT UNSIGNED NOT NULL,
    reason_code VARCHAR(32) NOT NULL COMMENT '系统故障或回执无法确认等原因',
    status VARCHAR(16) NOT NULL DEFAULT 'OPEN',
    active_reservation_id BIGINT UNSIGNED GENERATED ALWAYS AS (
        CASE WHEN status = 'OPEN' THEN reservation_id ELSE NULL END
    ) STORED COMMENT '同一预约最多一个未关闭复核',
    opened_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    resolved_by BIGINT UNSIGNED DEFAULT NULL,
    resolved_at DATETIME(3) DEFAULT NULL,
    resolution_code VARCHAR(32) DEFAULT NULL,
    resolution_note VARCHAR(500) DEFAULT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_review_active_reservation (active_reservation_id),
    KEY idx_review_reservation (reservation_id),
    KEY idx_review_status_opened (status, opened_at),
    KEY idx_review_resolver (resolved_by),
    CONSTRAINT fk_review_reservation FOREIGN KEY (reservation_id) REFERENCES reservation (id),
    CONSTRAINT fk_review_resolver FOREIGN KEY (resolved_by) REFERENCES sys_user (id),
    CONSTRAINT ck_review_status CHECK (status IN ('OPEN', 'RESOLVED')),
    CONSTRAINT ck_review_resolution CHECK (
        (status = 'OPEN' AND resolved_by IS NULL AND resolved_at IS NULL AND resolution_code IS NULL) OR
        (status = 'RESOLVED' AND resolved_by IS NOT NULL AND resolved_at IS NOT NULL AND
         resolution_code IS NOT NULL AND resolution_code IN ('CHECKIN_CONFIRMED', 'NO_SHOW', 'EXEMPT') AND
         resolution_note IS NOT NULL)
    )
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='预约异常人工复核';
