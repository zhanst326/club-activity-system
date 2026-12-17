package com.campus.club.credit.repository;

import com.campus.club.credit.dto.CreditDtos.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import java.sql.*;
import java.time.*;
import java.util.*;

@Repository
public class CreditRepository {
    private final JdbcTemplate jdbc;
    public CreditRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public record Original(long id, long activityId, long userId, int points, String kind) {}
    private static LocalDateTime time(ResultSet rs, String column) throws SQLException {
        Timestamp value = rs.getTimestamp(column); return value == null ? null : value.toLocalDateTime();
    }
    public List<Semester> semesters() {
        return jdbc.query("SELECT id,name,start_date,end_date FROM t_config_semester ORDER BY start_date DESC",
                (rs,i)->new Semester(rs.getLong("id"),rs.getString("name"),rs.getDate("start_date").toLocalDate(),rs.getDate("end_date").toLocalDate()));
    }
    public Semester semester(long id) { return semesters().stream().filter(s->s.id()==id).findFirst().orElse(null); }
    public Semester semesterAt(LocalDate date) {
        return semesters().stream().filter(s->!date.isBefore(s.startDate())&&!date.isAfter(s.endDate())).findFirst().orElse(null);
    }
    private static final String OWN = " FROM t_credit_record c JOIN t_activity_activity a ON a.id=c.activity_id WHERE c.user_id=? AND a.status='ENDED'";
    private static String period(Semester s) { return s==null ? "" : " AND a.start_at>=? AND a.start_at<?"; }
    private static ArrayList<Object> args(long user,Semester s) {
        var args=new ArrayList<Object>(); args.add(user);
        if(s!=null){args.add(s.startDate().atStartOfDay());args.add(s.endDate().plusDays(1).atStartOfDay());} return args;
    }
    public long net(long user, Semester s) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(c.points),0)"+OWN+period(s),Long.class,args(user,s).toArray());
    }
    public Summary mine(long user,Semester s,int page,int size) {
        String from=OWN+period(s); var params=args(user,s);
        long total=jdbc.queryForObject("SELECT COUNT(*)"+from,Long.class,params.toArray());
        long net=net(user,s); params.add(size);params.add((long)(page-1)*size);
        var items=jdbc.query("""
                SELECT c.id,c.activity_id,a.title,a.start_at,c.points,c.kind,c.original_id,c.recognized_at,c.reason,
                EXISTS(SELECT 1 FROM t_credit_record x WHERE x.original_id=c.id AND x.kind='REVERSAL') AS reversed
                """+from+" ORDER BY c.recognized_at DESC,c.id DESC LIMIT ? OFFSET ?",
                (rs,i)->new Item(rs.getLong("id"),rs.getLong("activity_id"),rs.getString("title"),time(rs,"start_at"),rs.getInt("points"),rs.getString("kind"),rs.getObject("original_id",Long.class),time(rs,"recognized_at"),rs.getString("reason"),rs.getBoolean("reversed")),params.toArray());
        return new Summary(s==null?null:s.id(),net,items,total,page,size);
    }
    // Candidate evidence includes missing awards, existing awards and already reversed awards.
    // The operator decides whether an existing award is erroneous; not every candidate is anomalous.
    private static final String EVIDENCE_FROM = """
        FROM (SELECT activity_id,user_id FROM t_credit_record
              UNION SELECT activity_id,user_id FROM t_signup_checkin WHERE valid=1) p
        JOIN t_activity_activity a ON a.id=p.activity_id
        JOIN t_user_user u ON u.id=p.user_id
        LEFT JOIN t_signup_checkin c ON c.activity_id=p.activity_id AND c.user_id=p.user_id AND c.valid=1
        LEFT JOIN t_signup_registration r ON r.id=c.registration_id AND r.activity_id=p.activity_id AND r.user_id=p.user_id AND r.status='ACTIVE'
        LEFT JOIN t_credit_record o ON o.activity_id=p.activity_id AND o.user_id=p.user_id AND o.kind IN ('BASE','SUPPLEMENT')
        WHERE a.status='ENDED'
        """;
    public Page<Evidence> evidence(Long activityId,String studentNo,int page,int size) {
        String from=EVIDENCE_FROM;var params=new ArrayList<Object>();
        if(activityId!=null){from+=" AND a.id=?";params.add(activityId);}
        if(studentNo!=null&&!studentNo.isBlank()){from+=" AND u.student_no=?";params.add(studentNo.trim());}
        long total=jdbc.queryForObject("SELECT COUNT(*) "+from,Long.class,params.toArray());
        params.add(size);params.add((long)(page-1)*size);
        var items=jdbc.query("""
            SELECT a.id AS activity_id,a.title,u.id AS user_id,u.student_no,u.name,a.points AS approved_points,
            c.checked_at,(r.id IS NOT NULL AND u.role='STUDENT') AS eligible,o.id AS original_id,o.points AS original_points,o.kind AS original_kind,
            EXISTS(SELECT 1 FROM t_credit_record x WHERE x.original_id=o.id AND x.kind='REVERSAL') AS reversed
            """+from+" ORDER BY a.id DESC,u.id,o.id LIMIT ? OFFSET ?",(rs,i)->new Evidence(rs.getLong("activity_id"),rs.getString("title"),rs.getLong("user_id"),rs.getString("student_no"),rs.getString("name"),rs.getInt("approved_points"),time(rs,"checked_at"),rs.getBoolean("eligible"),rs.getObject("original_id",Long.class),rs.getObject("original_points",Integer.class),rs.getString("original_kind"),rs.getBoolean("reversed")),params.toArray());
        return new Page<>(items,total,page,size);
    }
    public boolean eligible(long activity,long user) {
        return jdbc.queryForObject("""
            SELECT COUNT(*) FROM t_signup_checkin c
            JOIN t_signup_registration r ON r.id=c.registration_id AND r.activity_id=c.activity_id AND r.user_id=c.user_id
            JOIN t_user_user u ON u.id=c.user_id
            WHERE c.activity_id=? AND c.user_id=? AND c.valid=1 AND r.status='ACTIVE' AND u.role='STUDENT'
            """,Long.class,activity,user)>0;
    }
    public boolean hasOriginal(long activity,long user) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM t_credit_record WHERE activity_id=? AND user_id=? AND kind IN ('BASE','SUPPLEMENT')",Long.class,activity,user)>0;
    }
    public Original original(long id) {
        var rows=jdbc.query("SELECT id,activity_id,user_id,points,kind FROM t_credit_record WHERE id=? FOR UPDATE",(rs,i)->new Original(rs.getLong("id"),rs.getLong("activity_id"),rs.getLong("user_id"),rs.getInt("points"),rs.getString("kind")),id);
        return rows.isEmpty()?null:rows.getFirst();
    }
    public boolean reversed(long id) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM t_credit_record WHERE original_id=?",Long.class,id)>0;
    }
    public long append(long activity,long user,int points,String kind,Long originalId,String reason,LocalDateTime now) {
        var key=new GeneratedKeyHolder();
        jdbc.update(con->{var ps=con.prepareStatement("INSERT INTO t_credit_record(activity_id,user_id,points,kind,original_id,recognized_at,reason) VALUES(?,?,?,?,?,?,?)",Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1,activity);ps.setLong(2,user);ps.setInt(3,points);ps.setString(4,kind);
            if(originalId==null)ps.setNull(5,Types.BIGINT);else ps.setLong(5,originalId);
            ps.setTimestamp(6,Timestamp.valueOf(now));ps.setString(7,reason);return ps;},key);
        return Objects.requireNonNull(key.getKey()).longValue();
    }
}
