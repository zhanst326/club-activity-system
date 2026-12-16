package com.campus.club.participation.repository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;
@Repository
public class ActivityCancellationRepository {
    private final JdbcTemplate jdbc;
    public ActivityCancellationRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public List<Long> activeParticipants(long id){return jdbc.queryForList("SELECT DISTINCT user_id FROM t_signup_registration WHERE activity_id=? AND status='ACTIVE'",Long.class,id);}
    public int cancelRegistrations(long id,LocalDateTime now){return jdbc.update("UPDATE t_signup_registration SET status='CANCELLED',cancelled_at=? WHERE activity_id=? AND status='ACTIVE'",now,id);}
    /** System invalidation, not an administrator decision. */
    public void rejectPendingQuota(long id,LocalDateTime now){jdbc.update("UPDATE t_signup_quota_request SET status='REJECTED',reviewer_id=NULL,reviewed_at=?,opinion='活动已取消' WHERE activity_id=? AND status='PENDING'",now,id);}
}
