-- Read-only verification; run after schema.sql, indexes.sql and seed.sql.
SET NAMES utf8mb4;
USE `club_activity`;
SELECT DATABASE() AS db_name, VERSION() AS mysql_version, CURRENT_USER() AS account;
SELECT COUNT(*) AS expected_14_tables FROM information_schema.tables WHERE table_schema=DATABASE() AND table_type='BASE TABLE';
SELECT table_name, engine, table_collation FROM information_schema.tables WHERE table_schema=DATABASE() AND table_type='BASE TABLE' ORDER BY table_name;
SELECT COUNT(*) AS expected_21_foreign_keys FROM information_schema.referential_constraints WHERE constraint_schema=DATABASE();
SELECT table_name, constraint_name, constraint_type FROM information_schema.table_constraints WHERE table_schema=DATABASE() ORDER BY table_name,constraint_type,constraint_name;
SELECT table_name,index_name,non_unique,GROUP_CONCAT(column_name ORDER BY seq_in_index) AS index_columns
FROM information_schema.statistics WHERE table_schema=DATABASE() GROUP BY table_name,index_name,non_unique ORDER BY table_name,index_name;
SELECT student_no,name,role,enabled FROM t_user_user ORDER BY id;
SELECT id,name,status,valid_year FROM t_club_club ORDER BY id;
SELECT id,name,capacity,is_open FROM t_venue_venue ORDER BY id;
SELECT id,name,start_date,end_date FROM t_config_semester ORDER BY start_date;

SELECT 'DB-T01' AS table_id, 't_user_user' AS table_name, COUNT(*) AS row_count FROM `t_user_user`
UNION ALL
SELECT 'DB-T02' AS table_id, 't_club_club' AS table_name, COUNT(*) AS row_count FROM `t_club_club`
UNION ALL
SELECT 'DB-T03' AS table_id, 't_activity_activity' AS table_name, COUNT(*) AS row_count FROM `t_activity_activity`
UNION ALL
SELECT 'DB-T04' AS table_id, 't_signup_registration' AS table_name, COUNT(*) AS row_count FROM `t_signup_registration`
UNION ALL
SELECT 'DB-T05' AS table_id, 't_signup_checkin' AS table_name, COUNT(*) AS row_count FROM `t_signup_checkin`
UNION ALL
SELECT 'DB-T06' AS table_id, 't_venue_venue' AS table_name, COUNT(*) AS row_count FROM `t_venue_venue`
UNION ALL
SELECT 'DB-T07' AS table_id, 't_venue_booking' AS table_name, COUNT(*) AS row_count FROM `t_venue_booking`
UNION ALL
SELECT 'DB-T08' AS table_id, 't_credit_record' AS table_name, COUNT(*) AS row_count FROM `t_credit_record`
UNION ALL
SELECT 'DB-T09' AS table_id, 't_feedback_review' AS table_name, COUNT(*) AS row_count FROM `t_feedback_review`
UNION ALL
SELECT 'DB-T11' AS table_id, 't_club_review' AS table_name, COUNT(*) AS row_count FROM `t_club_review`
UNION ALL
SELECT 'DB-T12' AS table_id, 't_signup_quota_request' AS table_name, COUNT(*) AS row_count FROM `t_signup_quota_request`
UNION ALL
SELECT 'DB-T13' AS table_id, 't_message_message' AS table_name, COUNT(*) AS row_count FROM `t_message_message`
UNION ALL
SELECT 'DB-T14' AS table_id, 't_audit_log' AS table_name, COUNT(*) AS row_count FROM `t_audit_log`
UNION ALL
SELECT 'DB-T15' AS table_id, 't_config_semester' AS table_name, COUNT(*) AS row_count FROM `t_config_semester`;

-- Cross-row invariant diagnostics: each query must return 0 rows.
-- These queries diagnose existing data; they are not concurrency protection.
SELECT activity_id,user_id,COUNT(*) AS n FROM t_signup_registration WHERE status='ACTIVE' GROUP BY activity_id,user_id HAVING COUNT(*)>1;
SELECT a.id,a.capacity,COUNT(r.id) AS active_count FROM t_activity_activity a LEFT JOIN t_signup_registration r ON r.activity_id=a.id AND r.status='ACTIVE' GROUP BY a.id,a.capacity HAVING COUNT(r.id)>a.capacity;
SELECT activity_id,COUNT(*) AS n FROM t_venue_booking WHERE status='CONFIRMED' GROUP BY activity_id HAVING COUNT(*)>1;
SELECT a.id AS booking_a,b.id AS booking_b FROM t_venue_booking a JOIN t_venue_booking b ON a.id<b.id AND a.venue_id=b.venue_id AND a.start_at<b.end_at AND a.end_at>b.start_at WHERE a.status='CONFIRMED' AND b.status='CONFIRMED';
SELECT a.id AS activity_id,v.id AS venue_id FROM t_activity_activity a JOIN t_venue_booking b ON a.id=b.activity_id AND b.status='CONFIRMED' JOIN t_venue_venue v ON b.venue_id=v.id WHERE a.capacity>v.capacity OR a.start_at<>b.start_at OR a.end_at<>b.end_at;
SELECT c.id FROM t_signup_checkin c JOIN t_signup_registration r ON r.id=c.registration_id WHERE c.activity_id<>r.activity_id OR c.user_id<>r.user_id OR (c.valid=1 AND r.status<>'ACTIVE');
SELECT activity_id,user_id,COUNT(*) AS n FROM t_credit_record WHERE kind IN ('BASE','SUPPLEMENT') GROUP BY activity_id,user_id HAVING COUNT(*)>1;
SELECT c.id FROM t_credit_record c JOIN t_activity_activity a ON a.id=c.activity_id LEFT JOIN t_signup_checkin s ON s.activity_id=c.activity_id AND s.user_id=c.user_id AND s.valid=1 WHERE c.kind IN ('BASE','SUPPLEMENT') AND (a.status<>'ENDED' OR s.id IS NULL OR c.points<>a.points OR c.original_id IS NOT NULL);
SELECT c.id FROM t_credit_record c LEFT JOIN t_credit_record o ON o.id=c.original_id WHERE c.kind='REVERSAL' AND (o.id IS NULL OR o.kind NOT IN ('BASE','SUPPLEMENT') OR c.activity_id<>o.activity_id OR c.user_id<>o.user_id OR c.points<>-o.points OR c.reason IS NULL OR TRIM(c.reason)='');
SELECT r.id FROM t_feedback_review r JOIN t_activity_activity a ON a.id=r.activity_id LEFT JOIN t_signup_checkin s ON s.activity_id=r.activity_id AND s.user_id=r.user_id AND s.valid=1 WHERE a.status<>'ENDED' OR s.id IS NULL;
SELECT club_id,school_year,COUNT(*) AS n FROM t_club_review WHERE kind='ANNUAL' AND status='PENDING' GROUP BY club_id,school_year HAVING COUNT(*)>1;
SELECT a.id AS semester_a,b.id AS semester_b FROM t_config_semester a JOIN t_config_semester b ON a.id<b.id AND a.start_date<=b.end_date AND a.end_date>=b.start_date;
