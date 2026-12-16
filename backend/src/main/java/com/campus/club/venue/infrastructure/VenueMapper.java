package com.campus.club.venue.infrastructure;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.club.venue.domain.Venue;
import org.apache.ibatis.annotations.*;
import java.util.List;

@Mapper
public interface VenueMapper extends BaseMapper<Venue> {
    @Select("SELECT * FROM t_venue_venue WHERE id=#{id} FOR UPDATE")
    Venue lock(@Param("id") long id);
    @Select("SELECT * FROM t_venue_venue ORDER BY id LIMIT #{size} OFFSET #{offset}")
    List<Venue> page(@Param("size") int size,@Param("offset") long offset);
    @Select("SELECT COUNT(*) FROM t_venue_venue") long countAll();
}
