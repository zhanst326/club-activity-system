package com.campus.club.report.repository;
import com.campus.club.report.dto.ReportDtos.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
@Repository
public class ReportRepository {
    private final JdbcTemplate jdbc;
    public ReportRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public List<Option> semesters(){return jdbc.query("SELECT id,name FROM t_config_semester ORDER BY start_date DESC,id",(r,n)->new Option(r.getLong(1),r.getString(2)));}
    public List<Option> clubs(Long owner){return jdbc.query("SELECT id,name FROM t_club_club"+(owner==null?"":" WHERE leader_id=?")+" ORDER BY name,id",(r,n)->new Option(r.getLong(1),r.getString(2)),owner==null?new Object[0]:new Object[]{owner});}
    public List<String> types(Long owner){return jdbc.queryForList("SELECT DISTINCT a.type FROM t_activity_activity a JOIN t_club_club c ON c.id=a.club_id WHERE a.status='ENDED'"+(owner==null?"":" AND c.leader_id=?")+" ORDER BY a.type",String.class,owner==null?new Object[0]:new Object[]{owner});}
    public boolean semesterExists(long id){return jdbc.queryForObject("SELECT COUNT(*) FROM t_config_semester WHERE id=?",Long.class,id)>0;}
    public Long clubOwner(long id){return jdbc.query("SELECT leader_id FROM t_club_club WHERE id=?",(r,n)->r.getLong(1),id).stream().findFirst().orElse(null);}
    public List<Item> rows(Filters filter,Long owner){
        var args=new ArrayList<Object>();
        String where=" WHERE a.status='ENDED'";
        if(owner!=null){where+=" AND c.leader_id=?";args.add(owner);}
        if(filter.clubId()!=null){where+=" AND a.club_id=?";args.add(filter.clubId());}
        if(filter.type()!=null){where+=" AND a.type=?";args.add(filter.type());}
        if(filter.semesterId()!=null){where+=" AND (SELECT x.id FROM t_config_semester x WHERE a.start_at>=x.start_date AND a.start_at<DATE_ADD(x.end_date, INTERVAL 1 DAY) ORDER BY x.start_date DESC,x.id LIMIT 1)=?";args.add(filter.semesterId());}
        String sql="""
            WITH selected AS (
                SELECT a.id,a.club_id,c.name AS club_name,a.title,a.type,a.start_at,
                    (SELECT s.id FROM t_config_semester s WHERE a.start_at>=s.start_date
                     AND a.start_at<DATE_ADD(s.end_date, INTERVAL 1 DAY)
                     ORDER BY s.start_date DESC,s.id LIMIT 1) AS semester_id
                FROM t_activity_activity a JOIN t_club_club c ON c.id=a.club_id
            """+where+"""
            ), registrations AS (
                SELECT r.activity_id,COUNT(*) AS n FROM t_signup_registration r JOIN selected a ON a.id=r.activity_id
                WHERE r.status='ACTIVE' GROUP BY r.activity_id
            ), checkins AS (
                SELECT k.activity_id,COUNT(*) AS n FROM t_signup_checkin k JOIN selected a ON a.id=k.activity_id
                JOIN t_signup_registration r ON r.id=k.registration_id AND r.activity_id=k.activity_id AND r.user_id=k.user_id
                WHERE k.valid=1 AND r.status='ACTIVE' GROUP BY k.activity_id
            ), credits AS (
                SELECT p.activity_id,SUM(p.points) AS n FROM t_credit_record p JOIN selected a ON a.id=p.activity_id GROUP BY p.activity_id
            ), reviews AS (
                SELECT v.activity_id,COUNT(*) AS n,SUM(v.rating) AS score FROM t_feedback_review v JOIN selected a ON a.id=v.activity_id GROUP BY v.activity_id
            )
            SELECT a.*,s.name AS semester_name,COALESCE(r.n,0) AS registrations,COALESCE(k.n,0) AS checkins,
              COALESCE(p.n,0) AS points,COALESCE(v.n,0) AS reviews,COALESCE(v.score,0) AS score
            FROM selected a LEFT JOIN t_config_semester s ON s.id=a.semester_id
            LEFT JOIN registrations r ON r.activity_id=a.id LEFT JOIN checkins k ON k.activity_id=a.id
            LEFT JOIN credits p ON p.activity_id=a.id LEFT JOIN reviews v ON v.activity_id=a.id
            ORDER BY a.start_at DESC,a.id DESC
            """;
        return jdbc.query(sql,(r,n)->{
            long count=r.getLong("reviews"),sum=r.getLong("score");
            var m=new Metrics(1,r.getLong("registrations"),r.getLong("checkins"),r.getLong("points"),count,sum,
                count==0?null:BigDecimal.valueOf(sum).divide(BigDecimal.valueOf(count),2,RoundingMode.HALF_UP));
            return new Item(r.getLong("id"),r.getLong("club_id"),r.getString("club_name"),r.getString("title"),r.getString("type"),r.getObject("start_at",LocalDateTime.class),r.getObject("semester_id",Long.class),r.getString("semester_name"),m);
        },args.toArray());
    }
}
