package com.campus.club.review.repository;

import com.campus.club.review.dto.ReviewDtos.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.*;
import java.math.BigDecimal;

@Repository
public class ReviewRepository {
    private final JdbcTemplate jdbc;
    public ReviewRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public record ActivityInfo(long id, long clubId, String status) {}
    public record Stats(long count, BigDecimal avg) {}
    public record RawComment(long id, int rating, String text, boolean visible) {}
    public record ReviewRef(long id, long activityId, boolean visible) {}
    private static final String ELIGIBLE = """
        EXISTS (SELECT 1 FROM t_signup_checkin k JOIN t_signup_registration r
            ON r.id=k.registration_id AND r.activity_id=k.activity_id AND r.user_id=k.user_id
            WHERE k.activity_id=a.id AND k.user_id=? AND k.valid=1 AND r.status='ACTIVE')
        """;
    private static final RowMapper<ActivityInfo> ACTIVITY = (r,n) -> new ActivityInfo(r.getLong("id"),r.getLong("club_id"),r.getString("status"));
    public Optional<ActivityInfo> activity(long id, boolean lock) {
        return jdbc.query("SELECT id,club_id,status FROM t_activity_activity WHERE id=?"+(lock?" FOR UPDATE":""),ACTIVITY,id).stream().findFirst();
    }
    public long owner(long club) {
        return Objects.requireNonNull(jdbc.queryForObject("SELECT leader_id FROM t_club_club WHERE id=?",Long.class,club));
    }
    public boolean eligible(long activity, long user) {
        return count("SELECT COUNT(*) FROM t_activity_activity a WHERE a.id=? AND "+ELIGIBLE,activity,user)>0;
    }
    public Optional<OwnReview> own(long activity,long user) {
        return jdbc.query("SELECT rating,comment,visible FROM t_feedback_review WHERE activity_id=? AND user_id=?",
            (r,n)->new OwnReview(r.getInt("rating"),r.getString("comment"),r.getBoolean("visible")),activity,user).stream().findFirst();
    }
    public long insert(long activity,long user,int rating,String comment,LocalDateTime now) {
        var key=new GeneratedKeyHolder();
        jdbc.update(c->{var p=c.prepareStatement("INSERT INTO t_feedback_review(activity_id,user_id,rating,comment,created_at,visible) VALUES(?,?,?,?,?,1)",Statement.RETURN_GENERATED_KEYS);
            p.setLong(1,activity);p.setLong(2,user);p.setInt(3,rating);p.setString(4,comment);p.setObject(5,now);return p;},key);
        return Objects.requireNonNull(key.getKey()).longValue();
    }
    public Page<ActivityOption> activities(String role,long user,int page,int size) {
        String from=" FROM t_activity_activity a JOIN t_club_club c ON c.id=a.club_id WHERE a.status='ENDED'";
        List<Object> where=new ArrayList<>();
        if (role.equals("STUDENT")) {from+=" AND "+ELIGIBLE;where.add(user);}
        else if(role.equals("LEADER")){from+=" AND c.leader_id=?";where.add(user);}
        long total=count("SELECT COUNT(*)"+from,where.toArray());
        String reviewed=role.equals("STUDENT")?"EXISTS(SELECT 1 FROM t_feedback_review f WHERE f.activity_id=a.id AND f.user_id=?)":"FALSE";
        List<Object> params=new ArrayList<>();if(role.equals("STUDENT"))params.add(user);params.addAll(where);params.add(size);params.add((long)(page-1)*size);
        var rows=jdbc.query("SELECT a.id,a.title,c.name AS club_name,"+reviewed+" AS reviewed"+from+" ORDER BY a.id DESC LIMIT ? OFFSET ?",
            (r,n)->new ActivityOption(r.getLong("id"),r.getString("title"),r.getString("club_name"),r.getBoolean("reviewed")),params.toArray());
        return new Page<>(rows,total,page,size);
    }
    public Stats stats(long activity){return jdbc.queryForObject("SELECT COUNT(*) AS n,ROUND(AVG(rating),2) AS avg_rating FROM t_feedback_review WHERE activity_id=?",
        (r,n)->new Stats(r.getLong("n"),r.getBigDecimal("avg_rating")),activity);}
    private String commentFilter(boolean admin){return " FROM t_feedback_review WHERE activity_id=? AND comment IS NOT NULL AND TRIM(comment)<>''"+(admin?"":" AND visible=1");}
    public long commentCount(long activity,boolean admin){return count("SELECT COUNT(*)"+commentFilter(admin),activity);}
    public List<RawComment> comments(long activity,boolean admin,int page,int size){
        return jdbc.query("SELECT id,rating,comment,visible"+commentFilter(admin)+" ORDER BY id DESC LIMIT ? OFFSET ?",
            (r,n)->new RawComment(r.getLong("id"),r.getInt("rating"),r.getString("comment"),r.getBoolean("visible")),activity,size,(long)(page-1)*size);
    }
    public List<String> identityTerms(){
        return jdbc.query("SELECT student_no,name FROM t_user_user",(r,n)->List.of(r.getString(1),r.getString(2))).stream().flatMap(List::stream).filter(s->!s.isBlank()).distinct().sorted(Comparator.comparingInt(String::length).reversed()).toList();
    }
    public Optional<ReviewRef> review(long id,boolean lock){return jdbc.query("SELECT id,activity_id,visible FROM t_feedback_review WHERE id=?"+(lock?" FOR UPDATE":""),
        (r,n)->new ReviewRef(r.getLong("id"),r.getLong("activity_id"),r.getBoolean("visible")),id).stream().findFirst();}
    public int hide(long id){return jdbc.update("UPDATE t_feedback_review SET visible=0 WHERE id=? AND visible=1",id);}
    private long count(String sql,Object... params){return Objects.requireNonNull(jdbc.queryForObject(sql,Long.class,params));}
}
