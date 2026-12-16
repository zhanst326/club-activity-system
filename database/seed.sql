-- S1 minimal local fixtures only. Run once on empty tables, as root.
-- All six accounts use the local demo password documented in README; never deploy these accounts.
-- No actual activity, check-in, credit or message records are fabricated here.
SET NAMES utf8mb4;
USE `club_activity`;
START TRANSACTION;

INSERT INTO t_user_user (id, student_no, name, role, credential_hash, enabled) VALUES
    (1, 'ADMIN001', '模拟管理员', 'ADMIN', '$2y$12$1UD/g9jxcUMitXtS6NOQRuZJnGVFYLCYPufg96hCzPQKTRwUB9qma', 1),
    (2, 'LEADER001', '模拟负责人甲', 'LEADER', '$2y$12$PHqE0GAzNmowUR8x4F3P5OWZferzk8xOpG5oqBjQqPi6TBX3r4GDO', 1),
    (3, 'LEADER002', '模拟负责人乙', 'LEADER', '$2y$12$VN2V3PuRkRRkjW4fjjYI/eCrfHYqBUBfaRZFg.SOqKRPLGML9BROG', 1),
    (4, 'STUDENT001', '模拟学生甲', 'STUDENT', '$2y$12$JYhsCPSXuRi0m1z.vicGeOGq7Kf7X664k0hETcIB3wD07WG/3lhKW', 1),
    (5, 'STUDENT002', '模拟学生乙', 'STUDENT', '$2y$12$nSLA9KyF2A2lt/XcE/GO3.Fvt52LcQyikIqXIpu.hZkSSVuRga/si', 1),
    (6, 'STUDENT003', '模拟学生丙', 'STUDENT', '$2y$12$SCVx76Ix4zoD.DJpneuG/OzOnw8xFROKNMUKyAZLTGyzZu8kOW8nu', 1);

INSERT INTO t_config_semester (id, name, start_date, end_date) VALUES
    (1, '2026-2027第一学期', '2026-09-01', '2027-01-31'),
    (2, '2026-2027第二学期', '2027-02-01', '2027-08-31');

INSERT INTO t_venue_venue (id, name, capacity, is_open) VALUES
    (1, '模拟活动室A', 30, 1),
    (2, '模拟报告厅B', 100, 1),
    (3, '模拟维护场地C', 20, 0);

INSERT INTO t_club_club (id, name, category, intro, contact, leader_id, valid_year, status) VALUES
    (1, '模拟科技社', '科技', '用于本地演示的模拟社团', NULL, 2, '2026-2027', 'ACTIVE'),
    (2, '模拟摄影社', '文艺', '用于注册审批测试的模拟社团', NULL, 3, NULL, 'PENDING');

INSERT INTO t_club_review (id, club_id, kind, school_year, materials, status, reviewer_id, opinion, submitted_at, reviewed_at) VALUES
    (1, 1, 'REGISTER', '2026-2027', '模拟注册材料', 'APPROVED', 1, '模拟审批通过', '2026-12-01 09:00:00', '2026-12-01 10:00:00'),
    (2, 2, 'REGISTER', '2026-2027', '模拟注册材料', 'PENDING', NULL, NULL, '2026-12-02 09:00:00', NULL);

INSERT INTO t_audit_log (id, operator_id, action, object_type, object_id, created_at, result) VALUES
    (1, 1, 'CLUB_REGISTER_APPROVE', 'CLUB', 1, '2026-12-01 10:00:00', '模拟审批通过');

INSERT INTO t_message_message (id, event_id, recipient_id, content, object_type, object_id, created_at, is_read) VALUES
    (1, 'DEMO:CLUB_REVIEW:1:APPROVED', 2, '模拟科技社注册审核通过', 'CLUB', 1, '2026-12-01 10:00:00', 0);

COMMIT;
