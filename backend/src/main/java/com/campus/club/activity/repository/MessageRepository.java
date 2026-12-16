package com.campus.club.activity.repository;
import com.campus.club.activity.dto.ActivityDtos.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.Objects;
@Repository
public class MessageRepository {
    private final JdbcTemplate jdbc;
    public MessageRepository(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public Page<MessageView> page(long owner,int page,int size){
        long total=Objects.requireNonNull(jdbc.queryForObject("SELECT COUNT(*) FROM t_message_message WHERE recipient_id=?",Long.class,owner));
        var items=jdbc.query("""
            SELECT m.id,m.content,m.object_type,m.object_id,m.created_at,m.is_read,a.status AS activity_status
            FROM t_message_message m LEFT JOIN t_activity_activity a ON m.object_type='ACTIVITY' AND a.id=m.object_id
            WHERE m.recipient_id=? ORDER BY m.created_at DESC,m.id DESC LIMIT ? OFFSET ?
            """,(rs,i)->new MessageView(rs.getLong("id"),rs.getString("content"),rs.getString("object_type"),rs.getLong("object_id"),rs.getObject("created_at",LocalDateTime.class),rs.getBoolean("is_read"),"PUBLISHED".equals(rs.getString("activity_status"))||"ENDED".equals(rs.getString("activity_status"))?"/activity/"+rs.getLong("object_id"):null),owner,size,(long)(page-1)*size);
        return new Page<>(items,total,page,size);
    }
    public boolean read(long owner,long id){
        jdbc.update("UPDATE t_message_message SET is_read=1 WHERE id=? AND recipient_id=?",id,owner);
        return Objects.requireNonNull(jdbc.queryForObject("SELECT COUNT(*) FROM t_message_message WHERE id=? AND recipient_id=?",Long.class,id,owner))==1;
    }
}
