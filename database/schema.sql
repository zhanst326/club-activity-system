-- S1 | SDD-G2-V1.0, chapter 5 | MySQL 8.0.46
-- Run only against the new, empty local club_activity schema.
-- No DROP, TRUNCATE, or disabling foreign keys. DDL is not transactional as a whole.
SET NAMES utf8mb4;
USE `club_activity`;

-- DB-T01 用户表
CREATE TABLE `t_user_user` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `student_no` VARCHAR(32) NOT NULL COMMENT '模拟学号/账号',
    `name` VARCHAR(64) NOT NULL COMMENT '模拟姓名',
    `role` VARCHAR(24) NOT NULL DEFAULT 'STUDENT' COMMENT 'STUDENT/LEADER/ADMIN',
    `credential_hash` VARCHAR(255) NOT NULL COMMENT '带盐口令摘要',
    `enabled` BOOLEAN NOT NULL DEFAULT 1 COMMENT '启用状态',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_user_no (`student_no`),
    CONSTRAINT ck_t01_01 CHECK (`role` IN ('STUDENT','LEADER','ADMIN')),
    CONSTRAINT ck_t01_02 CHECK (enabled IN (0,1))
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='用户表';

-- DB-T02 社团表
CREATE TABLE `t_club_club` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `name` VARCHAR(100) NOT NULL COMMENT '社团名称',
    `category` VARCHAR(32) NOT NULL COMMENT '类别',
    `intro` TEXT NOT NULL COMMENT '简介',
    `contact` VARCHAR(128) NULL DEFAULT NULL COMMENT '模拟联系方式',
    `leader_id` BIGINT NOT NULL COMMENT '负责人',
    `valid_year` VARCHAR(16) NULL DEFAULT NULL COMMENT '有效学年',
    `status` VARCHAR(24) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/ACTIVE/REJECTED',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_club_name (`name`),
    CONSTRAINT ck_t02_01 CHECK (status IN ('PENDING','ACTIVE','REJECTED')),
    CONSTRAINT fk_rel_01 FOREIGN KEY (`leader_id`) REFERENCES `t_user_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='社团表';

-- DB-T06 场地表
CREATE TABLE `t_venue_venue` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `name` VARCHAR(100) NOT NULL COMMENT '场地名称',
    `capacity` INT NOT NULL COMMENT '场地容量',
    `is_open` BOOLEAN NOT NULL DEFAULT 1 COMMENT '开放状态',
    PRIMARY KEY (`id`),
    CONSTRAINT ck_t06_01 CHECK (capacity > 0),
    CONSTRAINT ck_t06_02 CHECK (is_open IN (0,1))
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='场地表';

-- DB-T15 学期配置表
CREATE TABLE `t_config_semester` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `name` VARCHAR(32) NOT NULL COMMENT '学期名称',
    `start_date` DATE NOT NULL COMMENT '开始日期（含）',
    `end_date` DATE NOT NULL COMMENT '结束日期（含）',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_semester_name (`name`),
    CONSTRAINT ck_t15_01 CHECK (start_date <= end_date)
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='学期配置表';

-- DB-T03 活动表
CREATE TABLE `t_activity_activity` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `club_id` BIGINT NOT NULL COMMENT '主办社团',
    `title` VARCHAR(128) NOT NULL COMMENT '标题',
    `type` VARCHAR(32) NOT NULL COMMENT '活动类型',
    `reg_start` DATETIME NOT NULL COMMENT '报名开始',
    `reg_end` DATETIME NOT NULL COMMENT '报名截止',
    `start_at` DATETIME NOT NULL COMMENT '活动开始',
    `end_at` DATETIME NOT NULL COMMENT '活动结束',
    `check_start` DATETIME NOT NULL COMMENT '签到开始',
    `check_end` DATETIME NOT NULL COMMENT '签到截止',
    `capacity` INT NOT NULL COMMENT '活动名额',
    `points` INT NOT NULL COMMENT '审批确定积分',
    `status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT/PENDING/REJECTED/PUBLISHED/ENDED/CANCELLED',
    `description` TEXT NOT NULL COMMENT '活动说明',
    `code_hash` VARCHAR(255) NULL DEFAULT NULL COMMENT '签到码带盐校验摘要',
    `code_cipher` VARCHAR(512) NULL DEFAULT NULL COMMENT '签到码加密值（仅负责人可读取）',
    `reviewer_id` BIGINT NULL DEFAULT NULL COMMENT '活动审核人',
    `reviewed_at` DATETIME NULL DEFAULT NULL COMMENT '审核时间',
    `review_opinion` VARCHAR(512) NULL DEFAULT NULL COMMENT '审核意见',
    `closed_at` DATETIME NULL DEFAULT NULL COMMENT '结项时间',
    PRIMARY KEY (`id`),
    CONSTRAINT ck_t03_01 CHECK (status IN ('DRAFT','PENDING','REJECTED','PUBLISHED','ENDED','CANCELLED')),
    CONSTRAINT ck_t03_02 CHECK (capacity > 0),
    CONSTRAINT ck_t03_03 CHECK (points BETWEEN 0 AND 10),
    CONSTRAINT ck_t03_04 CHECK (reg_start < reg_end AND reg_end <= start_at AND start_at < end_at),
    CONSTRAINT ck_t03_05 CHECK (start_at <= check_start AND check_start < check_end AND check_end <= end_at),
    CONSTRAINT fk_rel_02 FOREIGN KEY (`club_id`) REFERENCES `t_club_club` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_rel_03 FOREIGN KEY (`reviewer_id`) REFERENCES `t_user_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='活动表';

-- DB-T04 报名表
CREATE TABLE `t_signup_registration` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `activity_id` BIGINT NOT NULL COMMENT '活动',
    `user_id` BIGINT NOT NULL COMMENT '学生',
    `registered_at` DATETIME NOT NULL COMMENT '报名时间',
    `cancelled_at` DATETIME NULL DEFAULT NULL COMMENT '取消时间',
    `status` VARCHAR(24) NOT NULL DEFAULT 'ACTIVE' COMMENT 'ACTIVE/CANCELLED',
    PRIMARY KEY (`id`),
    CONSTRAINT ck_t04_01 CHECK (status IN ('ACTIVE','CANCELLED')),
    CONSTRAINT fk_rel_04 FOREIGN KEY (`activity_id`) REFERENCES `t_activity_activity` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_rel_05 FOREIGN KEY (`user_id`) REFERENCES `t_user_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='报名表';

-- DB-T05 签到表
CREATE TABLE `t_signup_checkin` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `activity_id` BIGINT NOT NULL COMMENT '活动',
    `user_id` BIGINT NOT NULL COMMENT '学生',
    `registration_id` BIGINT NOT NULL COMMENT '有效报名',
    `checked_at` DATETIME NOT NULL COMMENT '签到时间',
    `valid` BOOLEAN NOT NULL DEFAULT 1 COMMENT '有效状态',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_checkin_user (`activity_id`, `user_id`),
    UNIQUE KEY uk_checkin_registration (`registration_id`),
    CONSTRAINT ck_t05_01 CHECK (valid IN (0,1)),
    CONSTRAINT fk_rel_06 FOREIGN KEY (`activity_id`) REFERENCES `t_activity_activity` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_rel_07 FOREIGN KEY (`user_id`) REFERENCES `t_user_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_rel_08 FOREIGN KEY (`registration_id`) REFERENCES `t_signup_registration` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='签到表';

-- DB-T07 预约表
CREATE TABLE `t_venue_booking` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `activity_id` BIGINT NOT NULL COMMENT '活动',
    `venue_id` BIGINT NOT NULL COMMENT '场地',
    `start_at` DATETIME NOT NULL COMMENT '预约开始',
    `end_at` DATETIME NOT NULL COMMENT '预约结束',
    `status` VARCHAR(24) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/CONFIRMED/RELEASED/REJECTED',
    PRIMARY KEY (`id`),
    CONSTRAINT ck_t07_01 CHECK (status IN ('PENDING','CONFIRMED','RELEASED','REJECTED')),
    CONSTRAINT ck_t07_02 CHECK (start_at < end_at),
    CONSTRAINT fk_rel_09 FOREIGN KEY (`activity_id`) REFERENCES `t_activity_activity` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_rel_10 FOREIGN KEY (`venue_id`) REFERENCES `t_venue_venue` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='预约表';

-- DB-T08 积分记录表
CREATE TABLE `t_credit_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `activity_id` BIGINT NOT NULL COMMENT '活动',
    `user_id` BIGINT NOT NULL COMMENT '学生',
    `points` INT NOT NULL COMMENT '积分变化量',
    `kind` VARCHAR(24) NOT NULL DEFAULT 'BASE' COMMENT 'BASE/SUPPLEMENT/REVERSAL',
    `original_id` BIGINT NULL DEFAULT NULL COMMENT '被冲正原记录',
    `recognized_at` DATETIME NOT NULL COMMENT '认定时间',
    `reason` VARCHAR(512) NULL DEFAULT NULL COMMENT '纠错理由',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_credit_reverse (`original_id`),
    CONSTRAINT ck_t08_01 CHECK (kind IN ('BASE','SUPPLEMENT','REVERSAL')),
    CONSTRAINT ck_t08_02 CHECK (points BETWEEN -10 AND 10),
    CONSTRAINT ck_t08_03 CHECK ((kind IN ('BASE','SUPPLEMENT') AND points >= 0) OR (kind = 'REVERSAL' AND points <= 0)),
    CONSTRAINT fk_rel_11 FOREIGN KEY (`activity_id`) REFERENCES `t_activity_activity` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_rel_12 FOREIGN KEY (`user_id`) REFERENCES `t_user_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_rel_13 FOREIGN KEY (`original_id`) REFERENCES `t_credit_record` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='积分记录表';

-- DB-T09 评价表
CREATE TABLE `t_feedback_review` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `activity_id` BIGINT NOT NULL COMMENT '活动',
    `user_id` BIGINT NOT NULL COMMENT '学生',
    `rating` INT NOT NULL COMMENT '评分',
    `comment` TEXT NULL COMMENT '可选评论',
    `created_at` DATETIME NOT NULL COMMENT '评价时间',
    `visible` BOOLEAN NOT NULL DEFAULT 1 COMMENT '评论可见',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_review (`activity_id`, `user_id`),
    CONSTRAINT ck_t09_01 CHECK (rating BETWEEN 1 AND 5),
    CONSTRAINT ck_t09_02 CHECK (visible IN (0,1)),
    CONSTRAINT fk_rel_14 FOREIGN KEY (`activity_id`) REFERENCES `t_activity_activity` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_rel_15 FOREIGN KEY (`user_id`) REFERENCES `t_user_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='评价表';

-- DB-T11 社团审核申请表
CREATE TABLE `t_club_review` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `club_id` BIGINT NOT NULL COMMENT '社团',
    `kind` VARCHAR(24) NOT NULL DEFAULT 'REGISTER' COMMENT 'REGISTER/ANNUAL',
    `school_year` VARCHAR(16) NOT NULL COMMENT '申请学年',
    `materials` TEXT NOT NULL COMMENT '注册/年审材料',
    `status` VARCHAR(24) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED',
    `reviewer_id` BIGINT NULL DEFAULT NULL COMMENT '审核人',
    `opinion` VARCHAR(512) NULL DEFAULT NULL COMMENT '审核意见',
    `submitted_at` DATETIME NOT NULL COMMENT '提交时间',
    `reviewed_at` DATETIME NULL DEFAULT NULL COMMENT '审核时间',
    PRIMARY KEY (`id`),
    CONSTRAINT ck_t11_01 CHECK (kind IN ('REGISTER','ANNUAL')),
    CONSTRAINT ck_t11_02 CHECK (status IN ('PENDING','APPROVED','REJECTED')),
    CONSTRAINT fk_rel_16 FOREIGN KEY (`club_id`) REFERENCES `t_club_club` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_rel_17 FOREIGN KEY (`reviewer_id`) REFERENCES `t_user_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='社团审核申请表';

-- DB-T12 名额调整申请表
CREATE TABLE `t_signup_quota_request` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `activity_id` BIGINT NOT NULL COMMENT '活动',
    `old_capacity` INT NOT NULL COMMENT '原名额',
    `new_capacity` INT NOT NULL COMMENT '新名额',
    `status` VARCHAR(24) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED',
    `reviewer_id` BIGINT NULL DEFAULT NULL COMMENT '管理员',
    `opinion` VARCHAR(512) NULL DEFAULT NULL COMMENT '审核意见',
    `submitted_at` DATETIME NOT NULL COMMENT '申请时间',
    `reviewed_at` DATETIME NULL DEFAULT NULL COMMENT '审核时间',
    PRIMARY KEY (`id`),
    CONSTRAINT ck_t12_01 CHECK (old_capacity > 0),
    CONSTRAINT ck_t12_02 CHECK (new_capacity > 0),
    CONSTRAINT ck_t12_03 CHECK (status IN ('PENDING','APPROVED','REJECTED')),
    CONSTRAINT fk_rel_18 FOREIGN KEY (`activity_id`) REFERENCES `t_activity_activity` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT,
    CONSTRAINT fk_rel_19 FOREIGN KEY (`reviewer_id`) REFERENCES `t_user_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='名额调整申请表';

-- DB-T13 站内消息表
CREATE TABLE `t_message_message` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `event_id` VARCHAR(128) NOT NULL COMMENT '稳定业务事件标识',
    `recipient_id` BIGINT NOT NULL COMMENT '接收人',
    `content` TEXT NOT NULL COMMENT '消息正文',
    `object_type` VARCHAR(32) NOT NULL COMMENT '关联对象类型',
    `object_id` BIGINT NOT NULL COMMENT '关联对象ID',
    `created_at` DATETIME NOT NULL COMMENT '生成时间',
    `is_read` BOOLEAN NOT NULL DEFAULT 0 COMMENT '已读状态',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_event_recipient (`event_id`, `recipient_id`),
    CONSTRAINT ck_t13_01 CHECK (is_read IN (0,1)),
    CONSTRAINT fk_rel_20 FOREIGN KEY (`recipient_id`) REFERENCES `t_user_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='站内消息表';

-- DB-T14 审计记录表
CREATE TABLE `t_audit_log` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    `operator_id` BIGINT NOT NULL COMMENT '操作者',
    `action` VARCHAR(48) NOT NULL COMMENT '操作类型',
    `object_type` VARCHAR(32) NOT NULL COMMENT '对象类型',
    `object_id` BIGINT NOT NULL COMMENT '对象ID',
    `created_at` DATETIME NOT NULL COMMENT '操作时间',
    `result` VARCHAR(512) NOT NULL COMMENT '结果/原因摘要',
    PRIMARY KEY (`id`),
    CONSTRAINT fk_rel_21 FOREIGN KEY (`operator_id`) REFERENCES `t_user_user` (`id`) ON DELETE RESTRICT ON UPDATE RESTRICT
) ENGINE=InnoDB DEFAULT CHARACTER SET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='审计记录表';

