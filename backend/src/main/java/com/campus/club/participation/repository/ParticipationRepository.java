package com.campus.club.participation.repository;
import com.campus.club.participation.dto.ParticipationDtos.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.*;
@Repository
public class ParticipationRepository {
    private final JdbcTemplate jdbc;
    public ParticipationRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public static LocalDateTime time(ResultSet rs,String key)throws SQLException{return rs.getObject(key,LocalDateTime.class);}
    public Long owner(long club){return jdbc.queryForObject("SELECT leader_id FROM t_club_club WHERE id=?",Long.class,club);}
    public long count(long id){return jdbc.queryForObject("SELECT COUNT(*) FROM t_signup_registration WHERE activity_id=? AND status='ACTIVE'",Long.class,id);}
    public Long active(long id,long user){return jdbc.queryForList("SELECT id FROM t_signup_registration WHERE activity_id=? AND user_id=? AND status='ACTIVE'",Long.class,id,user).stream().findFirst().orElse(null);}
    public long register(long id,long user,LocalDateTime now){jdbc.update("INSERT INTO t_signup_registration(activity_id,user_id,registered_at,status) VALUES(?,?,?,'ACTIVE')",id,user,now);return Objects.requireNonNull(active(id,user));}
    public int cancel(long reg,LocalDateTime now){return jdbc.update("UPDATE t_signup_registration SET status='CANCELLED',cancelled_at=? WHERE id=? AND status='ACTIVE'",now,reg);}
    public Long checkinId(long id,long user){return jdbc.queryForList("SELECT id FROM t_signup_checkin WHERE activity_id=? AND user_id=? AND valid=1",Long.class,id,user).stream().findFirst().orElse(null);}
    public boolean checked(long id,long user){return jdbc.queryForObject("SELECT COUNT(*) FROM t_signup_checkin WHERE activity_id=? AND user_id=?",Long.class,id,user)>0;}
    public Long registrationActivity(long reg,long user){return jdbc.queryForList("SELECT activity_id FROM t_signup_registration WHERE id=? AND user_id=?",Long.class,reg,user).stream().findFirst().orElse(null);}
    public void check(long id,long user,long reg,LocalDateTime now){jdbc.update("INSERT INTO t_signup_checkin(activity_id,user_id,registration_id,checked_at,valid) VALUES(?,?,?,?,1)",id,user,reg,now);}
    public List<Long> eligible(long id){return jdbc.queryForList("SELECT c.user_id FROM t_signup_checkin c JOIN t_signup_registration r ON r.id=c.registration_id AND r.activity_id=c.activity_id AND r.user_id=c.user_id WHERE c.activity_id=? AND c.valid=1 AND r.status='ACTIVE' ORDER BY c.user_id",Long.class,id);}
    public Page<Registration> mine(long user,int page,int size){String from=" FROM t_signup_registration r JOIN t_activity_activity a ON a.id=r.activity_id LEFT JOIN t_signup_checkin c ON c.registration_id=r.id AND c.valid=1 WHERE r.user_id=?";long total=jdbc.queryForObject("SELECT COUNT(*)"+from,Long.class,user);var items=jdbc.query("SELECT r.id,r.activity_id,a.title,r.status,r.registered_at,r.cancelled_at,c.id AS check_id,a.status AS activity_status"+from+" ORDER BY r.id DESC LIMIT ? OFFSET ?",(rs,i)->new Registration(rs.getLong("id"),rs.getLong("activity_id"),rs.getString("title"),rs.getString("status"),time(rs,"registered_at"),time(rs,"cancelled_at"),rs.getObject("check_id")!=null,rs.getString("activity_status")),user,size,(page-1)*size);return new Page<>(items,total,page,size);}
    private static final String MEMBERS=" FROM t_signup_registration r JOIN t_user_user u ON u.id=r.user_id LEFT JOIN t_signup_checkin c ON c.registration_id=r.id AND c.valid=1 WHERE r.activity_id=? AND r.status='ACTIVE'";
    private static final String MEMBER_SELECT="SELECT r.id,u.id AS user_id,u.student_no,u.name,r.registered_at,c.checked_at";
    private static Member member(ResultSet rs,int i)throws SQLException{return new Member(rs.getLong("id"),rs.getLong("user_id"),rs.getString("student_no"),rs.getString("name"),time(rs,"registered_at"),time(rs,"checked_at"));}
    public Page<Member> members(long id,int page,int size){return new Page<>(jdbc.query(MEMBER_SELECT+MEMBERS+" ORDER BY r.id LIMIT ? OFFSET ?",ParticipationRepository::member,id,size,(page-1)*size),count(id),page,size);}
    public List<Member> allMembers(long id){return jdbc.query(MEMBER_SELECT+MEMBERS+" ORDER BY r.id",ParticipationRepository::member,id);}
    public boolean pending(long id){return jdbc.queryForObject("SELECT COUNT(*) FROM t_signup_quota_request WHERE activity_id=? AND status='PENDING'",Long.class,id)>0;}
    public long requestQuota(long id,int old,int next,LocalDateTime now){jdbc.update("INSERT INTO t_signup_quota_request(activity_id,old_capacity,new_capacity,status,submitted_at) VALUES(?,?,?,'PENDING',?)",id,old,next,now);return jdbc.queryForObject("SELECT id FROM t_signup_quota_request WHERE activity_id=? AND status='PENDING'",Long.class,id);}
    private static final String QUOTAS=" FROM t_signup_quota_request q JOIN t_activity_activity a ON a.id=q.activity_id JOIN t_club_club c ON c.id=a.club_id";
    private static final String QUOTA_SELECT="SELECT q.*,a.title,a.capacity AS current_capacity";
    private static Quota quota(ResultSet rs,int i)throws SQLException{return new Quota(rs.getLong("id"),rs.getLong("activity_id"),rs.getString("title"),rs.getInt("old_capacity"),rs.getInt("new_capacity"),rs.getString("status"),rs.getString("opinion"),time(rs,"submitted_at"),time(rs,"reviewed_at"),rs.getLong("id"),rs.getInt("current_capacity"));}
    public Quota quota(long id){return jdbc.query(QUOTA_SELECT+QUOTAS+" WHERE q.id=?",ParticipationRepository::quota,id).stream().findFirst().orElse(null);}
    public Page<Quota> quotas(Long owner,String status,int page,int size){String where=" WHERE 1=1";List<Object> args=new ArrayList<>();if(owner!=null){where+=" AND c.leader_id=?";args.add(owner);}if(status!=null&&!status.isBlank()){where+=" AND q.status=?";args.add(status);}long total=jdbc.queryForObject("SELECT COUNT(*)"+QUOTAS+where,Long.class,args.toArray());args.add(size);args.add((page-1)*size);return new Page<>(jdbc.query(QUOTA_SELECT+QUOTAS+where+" ORDER BY q.id DESC LIMIT ? OFFSET ?",ParticipationRepository::quota,args.toArray()),total,page,size);}
    public int decision(long id,String status,long reviewer,String opinion,LocalDateTime now){return jdbc.update("UPDATE t_signup_quota_request SET status=?,reviewer_id=?,opinion=?,reviewed_at=? WHERE id=? AND status='PENDING'",status,reviewer,opinion,now,id);}
    public int capacity(long id,int capacity){return jdbc.update("UPDATE t_activity_activity SET capacity=? WHERE id=? AND status='PUBLISHED'",capacity,id);}
    public int close(long id,LocalDateTime now){return jdbc.update("UPDATE t_activity_activity SET status='ENDED',closed_at=?,code_hash=NULL,code_cipher=NULL WHERE id=? AND status='PUBLISHED'",now,id);}
}
