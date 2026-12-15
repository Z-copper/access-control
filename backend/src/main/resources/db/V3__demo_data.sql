-- 仅用于已选择且已执行 01_建表草稿.sql 的全新隔离测试数据库。
-- 不包含真实用户、密码、设备凭证或 AI KEY；不用于生产数据。
INSERT INTO sys_role (id, role_code, role_name, status) VALUES
    (1, 'STUDENT', '学生', 'ENABLED'),
    (2, 'ROOM_ADMIN', '房间管理员', 'ENABLED'),
    (3, 'SYSTEM_ADMIN', '系统管理员', 'ENABLED');

-- 两类资源每日上限均为3；活动室按使用日计数；驳回、撤回或成功取消后返还次数。
INSERT INTO room_type
    (id, type_code, type_name, requires_approval, max_duration_minutes, slot_minutes,
     max_advance_days, daily_limit, cancel_before_minutes, password_early_minutes,
     checkin_deadline_minutes, receipt_ttl_seconds)
VALUES
    (1, 'STUDY', '自习间', 0, 240, 30, 1, 3, 30, 15, 15, 30),
    (2, 'ACTIVITY', '活动室', 1, 240, 30, 3, 3, 1440, 15, 15, 30);

INSERT INTO building (id, building_code, building_name, status)
VALUES (1, 'DEMO-BUILDING', '测试楼', 'ENABLED');

INSERT INTO room (id, building_id, room_type_id, room_code, room_name, capacity, status)
VALUES (1, 1, 1, 'DEMO-101', '测试自习间', 1, 'OPEN'),
       (2, 1, 2, 'DEMO-201', '测试活动室', 30, 'OPEN');

-- 设备初始为停用且无凭证；不能凭这些演示数据通过设备鉴权。
INSERT INTO door_lock (id, device_code, room_id, status)
VALUES (1, 'DEMO-LOCK-101', 1, 'DISABLED'),
       (2, 'DEMO-LOCK-201', 2, 'DISABLED');

-- 休息时间为每天22:00至次日06:00，禁止房间使用；申请提交不受此时间限制。
INSERT INTO campus_operating_policy (id, rest_start, rest_end, policy_version)
VALUES (1, '22:00:00', '06:00:00', 1);
