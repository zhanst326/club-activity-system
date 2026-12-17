-- S1 | Run once after schema.sql.
-- Unique indexes IDX-01/02/10/11/13/15/16 and uk_semester_name (IDX-19) are in schema.sql.
-- Remaining 12 named nonunique indexes follow the design report.
USE `club_activity`;

-- IDX-03
CREATE INDEX ix_club_year ON `t_club_review` (`club_id`, `school_year`, `kind`, `status`);

-- IDX-04
CREATE INDEX ix_activity_filter ON `t_activity_activity` (`status`, `start_at`, `club_id`, `type`);

-- IDX-05
CREATE INDEX ix_booking_overlap ON `t_venue_booking` (`venue_id`, `status`, `start_at`, `end_at`);

-- IDX-06
CREATE INDEX ix_booking_activity ON `t_venue_booking` (`activity_id`, `status`);

-- IDX-07
CREATE INDEX ix_registration_count ON `t_signup_registration` (`activity_id`, `status`, `user_id`);

-- IDX-08
CREATE INDEX ix_registration_user ON `t_signup_registration` (`user_id`, `status`, `activity_id`);

-- IDX-09
CREATE INDEX ix_quota_activity ON `t_signup_quota_request` (`activity_id`, `status`);

-- IDX-12
CREATE INDEX ix_credit_base ON `t_credit_record` (`activity_id`, `user_id`, `kind`);

-- IDX-14
CREATE INDEX ix_credit_user ON `t_credit_record` (`user_id`, `activity_id`, `recognized_at`);

-- IDX-17
CREATE INDEX ix_message_recipient ON `t_message_message` (`recipient_id`, `created_at`);

-- IDX-18
CREATE INDEX ix_audit_object ON `t_audit_log` (`object_type`, `object_id`, `created_at`);

-- IDX-19
CREATE INDEX ix_semester_range ON `t_config_semester` (`start_date`, `end_date`);

