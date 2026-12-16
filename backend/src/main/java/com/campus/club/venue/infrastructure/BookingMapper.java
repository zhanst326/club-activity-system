package com.campus.club.venue.infrastructure;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.club.venue.domain.Booking;
import org.apache.ibatis.annotations.*;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface BookingMapper extends BaseMapper<Booking> {
    @Select("""
        SELECT * FROM t_venue_booking WHERE activity_id=#{id}
        AND status IN ('PENDING','CONFIRMED') ORDER BY id
        """)
    List<Booking> live(@Param("id") long id);
    @Select("""
        SELECT COUNT(*) FROM t_venue_booking WHERE venue_id=#{venue} AND status='CONFIRMED'
        AND start_at < #{end} AND end_at > #{start} AND id <> #{exclude}
        """)
    long overlaps(@Param("venue") long venue,@Param("start") LocalDateTime start,@Param("end") LocalDateTime end,@Param("exclude") long exclude);
    @Select("""
        SELECT COALESCE(MAX(a.capacity),0) FROM t_venue_booking b JOIN t_activity_activity a ON a.id=b.activity_id
        WHERE b.venue_id=#{venue} AND b.status='CONFIRMED'
        """)
    int maxConfirmedCapacity(@Param("venue") long venue);
    @Update("UPDATE t_venue_booking SET status=#{next} WHERE id=#{id} AND status=#{previous}")
    int transition(@Param("id") long id,@Param("previous") String previous,@Param("next") String next);
    @Select("""
        SELECT b.* FROM t_venue_booking b JOIN t_activity_activity a ON a.id=b.activity_id
        JOIN t_club_club c ON c.id=a.club_id WHERE c.leader_id=#{owner} ORDER BY b.id DESC LIMIT 100
        """)
    List<Booking> mine(@Param("owner") long owner);
}
