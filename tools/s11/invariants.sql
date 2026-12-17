-- Run in Workbench against the business database, with writes paused. Every violation count should be 0.
USE club_activity;
SELECT 'duplicate_active_registration' AS check_name, COUNT(*) AS violations FROM (
 SELECT activity_id,user_id FROM t_signup_registration WHERE status='ACTIVE' GROUP BY activity_id,user_id HAVING COUNT(*)>1
) x
UNION ALL SELECT 'over_capacity',COUNT(*) FROM (
 SELECT a.id FROM t_activity_activity a JOIN t_signup_registration r ON r.activity_id=a.id AND r.status='ACTIVE' GROUP BY a.id,a.capacity HAVING COUNT(*)>a.capacity
) x
UNION ALL SELECT 'confirmed_booking_overlap',COUNT(*) FROM t_venue_booking a JOIN t_venue_booking b ON a.id<b.id AND a.venue_id=b.venue_id AND a.start_at<b.end_at AND a.end_at>b.start_at WHERE a.status='CONFIRMED' AND b.status='CONFIRMED'
UNION ALL SELECT 'confirmed_booking_capacity_or_time',COUNT(*) FROM t_venue_booking b JOIN t_activity_activity a ON a.id=b.activity_id JOIN t_venue_venue v ON v.id=b.venue_id WHERE b.status='CONFIRMED' AND (a.capacity>v.capacity OR a.start_at<>b.start_at OR a.end_at<>b.end_at OR a.status NOT IN ('PUBLISHED','ENDED'))
UNION ALL SELECT 'published_without_single_booking',COUNT(*) FROM (
 SELECT a.id FROM t_activity_activity a LEFT JOIN t_venue_booking b ON b.activity_id=a.id AND b.status='CONFIRMED' WHERE a.status='PUBLISHED' GROUP BY a.id HAVING COUNT(b.id)<>1
) x
UNION ALL SELECT 'cancelled_with_live_booking',COUNT(*) FROM t_activity_activity a JOIN t_venue_booking b ON b.activity_id=a.id WHERE a.status='CANCELLED' AND b.status IN ('PENDING','CONFIRMED')
UNION ALL SELECT 'cancelled_with_active_registration',COUNT(*) FROM t_activity_activity a JOIN t_signup_registration r ON r.activity_id=a.id WHERE a.status='CANCELLED' AND r.status='ACTIVE'
UNION ALL SELECT 'invalid_checkin_reference',COUNT(*) FROM t_signup_checkin c JOIN t_signup_registration r ON r.id=c.registration_id JOIN t_activity_activity a ON a.id=c.activity_id WHERE c.valid=1 AND (r.activity_id<>c.activity_id OR r.user_id<>c.user_id OR r.status<>'ACTIVE' OR c.checked_at<a.check_start OR c.checked_at>=a.check_end)
UNION ALL SELECT 'duplicate_original_credit',COUNT(*) FROM (
 SELECT activity_id,user_id FROM t_credit_record WHERE kind IN ('BASE','SUPPLEMENT') GROUP BY activity_id,user_id HAVING COUNT(*)>1
) x
UNION ALL SELECT 'invalid_original_credit',COUNT(*) FROM t_credit_record p JOIN t_activity_activity a ON a.id=p.activity_id WHERE p.kind IN ('BASE','SUPPLEMENT') AND (a.status<>'ENDED' OR p.points<>a.points OR NOT EXISTS (SELECT 1 FROM t_signup_checkin c JOIN t_signup_registration r ON r.id=c.registration_id AND r.user_id=c.user_id AND r.activity_id=c.activity_id WHERE c.activity_id=p.activity_id AND c.user_id=p.user_id AND c.valid=1 AND r.status='ACTIVE'))
UNION ALL SELECT 'missing_original_credit',COUNT(*) FROM t_signup_checkin c JOIN t_signup_registration r ON r.id=c.registration_id AND r.activity_id=c.activity_id AND r.user_id=c.user_id JOIN t_activity_activity a ON a.id=c.activity_id WHERE c.valid=1 AND r.status='ACTIVE' AND a.status='ENDED' AND NOT EXISTS (SELECT 1 FROM t_credit_record p WHERE p.activity_id=c.activity_id AND p.user_id=c.user_id AND p.kind IN ('BASE','SUPPLEMENT'))
UNION ALL SELECT 'invalid_reversal',COUNT(*) FROM t_credit_record p LEFT JOIN t_credit_record o ON p.original_id=o.id WHERE p.kind='REVERSAL' AND (o.id IS NULL OR o.kind NOT IN ('BASE','SUPPLEMENT') OR o.activity_id<>p.activity_id OR o.user_id<>p.user_id OR p.points<>-o.points)
UNION ALL SELECT 'invalid_review',COUNT(*) FROM t_feedback_review v JOIN t_activity_activity a ON a.id=v.activity_id WHERE a.status<>'ENDED' OR v.rating NOT BETWEEN 1 AND 5 OR NOT EXISTS (SELECT 1 FROM t_signup_checkin c JOIN t_signup_registration r ON r.id=c.registration_id AND r.activity_id=c.activity_id AND r.user_id=c.user_id WHERE c.activity_id=v.activity_id AND c.user_id=v.user_id AND c.valid=1 AND r.status='ACTIVE')
UNION ALL SELECT 'closed_or_cancelled_code_not_cleared',COUNT(*) FROM t_activity_activity WHERE status IN ('ENDED','CANCELLED') AND (code_hash IS NOT NULL OR code_cipher IS NOT NULL)
UNION ALL SELECT 'published_missing_code',COUNT(*) FROM t_activity_activity WHERE status='PUBLISHED' AND (code_hash IS NULL OR code_cipher IS NULL)
UNION ALL SELECT 'duplicate_message',COUNT(*) FROM (SELECT event_id,recipient_id FROM t_message_message GROUP BY event_id,recipient_id HAVING COUNT(*)>1) x;
-- If a check is nonzero, inspect matching rows; never delete/repair them blindly.
