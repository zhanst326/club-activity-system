package com.campus.club.activity.repository;
import com.campus.club.activity.domain.Activity;
import com.campus.club.activity.dto.ActivityDtos.*;
import com.campus.club.activity.infrastructure.ActivityMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.*;
import java.util.*;

@Repository
public class ActivityRepository {
    private final ActivityMapper activities;
    private final JdbcTemplate jdbc;
    public ActivityRepository(ActivityMapper activities,JdbcTemplate jdbc){this.activities=activities;this.jdbc=jdbc;}
    public Activity lock(long id){return activities.lock(id);}
    public Activity find(long id){return activities.selectById(id);}
    public int saveDraft(long id,ActivityInput in,String status){return activities.saveDraft(id,in,status);}
    public int decide(long id,String state,long reviewer,String opinion,LocalDateTime now,String hash,String cipher){return activities.decide(id,state,reviewer,opinion,now,hash,cipher);}
    public int cancel(long id){return activities.cancel(id);}
    public void publishNotices(long id,String title,LocalDateTime now){
        jdbc.update("""
            INSERT INTO t_message_message(event_id,recipient_id,content,object_type,object_id,created_at,is_read)
            SELECT ?,u.id,?,'ACTIVITY',?,?,0 FROM t_user_user u WHERE u.role='STUDENT' AND u.enabled=1
            ON DUPLICATE KEY UPDATE id=t_message_message.id
            ""","activity:"+id+":published","新活动已发布："+title,id,now);
    }
    private static final String FROM="""
         FROM t_activity_activity a JOIN t_club_club c ON c.id=a.club_id
         LEFT JOIN t_venue_booking b ON b.id=(SELECT MAX(b2.id) FROM t_venue_booking b2 WHERE b2.activity_id=a.id)
         LEFT JOIN t_venue_venue v ON v.id=b.venue_id
         """;
    private static final String SELECT="""
         SELECT a.id,a.club_id,c.name AS club_name,a.title,a.type,a.description,a.reg_start,a.reg_end,a.start_at,a.end_at,a.check_start,a.check_end,a.capacity,a.points,a.status,a.review_opinion,b.id AS booking_id,b.status AS booking_status,v.name AS venue_name,
         GREATEST(0,a.capacity-(SELECT COUNT(*) FROM t_signup_registration r WHERE r.activity_id=a.id AND r.status='ACTIVE')) AS remaining
         """;
    private static LocalDateTime time(ResultSet rs,String key)throws SQLException{return rs.getObject(key,LocalDateTime.class);}
    private ActivityView row(ResultSet rs,boolean privateView)throws SQLException{
        String status=rs.getString("status"),phase=status; LocalDateTime now=LocalDateTime.now(ZoneId.of("Asia/Shanghai"));
        if("PUBLISHED".equals(status)){
            if(now.isBefore(time(rs,"reg_start")))phase="BEFORE_REGISTRATION";
            else if(now.isBefore(time(rs,"reg_end")))phase="REGISTRATION_OPEN";
            else if(now.isBefore(time(rs,"start_at")))phase="WAITING_START";
            else if(now.isBefore(time(rs,"end_at")))phase="IN_PROGRESS";
            else phase="WAITING_CLOSE";
        }
        return new ActivityView(rs.getLong("id"),rs.getLong("club_id"),rs.getString("club_name"),rs.getString("title"),rs.getString("type"),rs.getString("description"),time(rs,"reg_start"),time(rs,"reg_end"),time(rs,"start_at"),time(rs,"end_at"),time(rs,"check_start"),time(rs,"check_end"),rs.getInt("capacity"),rs.getInt("points"),status,phase,rs.getObject("booking_id",Long.class),rs.getString("booking_status"),rs.getString("venue_name"),rs.getLong("remaining"),privateView?rs.getString("review_opinion"):null);
    }
    public Page<ActivityView> page(String scope,Long owner,String type,LocalDate date,Long clubId,String status,int page,int size){
        StringBuilder where=new StringBuilder(" WHERE 1=1"); List<Object> args=new ArrayList<>();
        switch(scope){
            case "PUBLIC" -> where.append(" AND a.status IN ('PUBLISHED','ENDED')");
            case "MINE" -> {where.append(" AND c.leader_id=?");args.add(owner);}
            case "ADMIN" -> where.append(" AND a.status IN ('PENDING','PUBLISHED','REJECTED','ENDED','CANCELLED')");
            default -> throw new IllegalArgumentException();
        }
        if(type!=null&&!type.isBlank()){where.append(" AND a.type=?");args.add(type.strip());}
        if(date!=null){where.append(" AND a.start_at>=? AND a.start_at<?");args.add(date.atStartOfDay());args.add(date.plusDays(1).atStartOfDay());}
        if(clubId!=null){where.append(" AND a.club_id=?");args.add(clubId);}
        if(status!=null&&!status.isBlank()){where.append(" AND a.status=?");args.add(status);}
        long total=Objects.requireNonNull(jdbc.queryForObject("SELECT COUNT(*) FROM t_activity_activity a JOIN t_club_club c ON c.id=a.club_id"+where,Long.class,args.toArray()));
        args.add(size);args.add((long)(page-1)*size);
        var rows=jdbc.query(SELECT+FROM+where+" ORDER BY a.start_at DESC,a.id DESC LIMIT ? OFFSET ?",(rs,i)->row(rs,!scope.equals("PUBLIC")),args.toArray());
        return new Page<>(rows,total,page,size);
    }
    public ActivityView detail(long id){return jdbc.query(SELECT+FROM+" WHERE a.id=? AND a.status IN ('PUBLISHED','ENDED')",(rs,i)->row(rs,false),id).stream().findFirst().orElse(null);}
}
