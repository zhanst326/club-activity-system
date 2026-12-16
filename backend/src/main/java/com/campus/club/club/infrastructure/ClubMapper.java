package com.campus.club.club.infrastructure;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.club.club.domain.Club;
import org.apache.ibatis.annotations.*;
import java.util.List;

@Mapper
public interface ClubMapper extends BaseMapper<Club> {
    @Select("SELECT * FROM t_club_club WHERE id=#{id} FOR UPDATE")
    Club lockById(@Param("id") long id);

    @Select("SELECT * FROM t_club_club WHERE name=#{name} FOR UPDATE")
    Club lockByName(@Param("name") String name);

    @Update("UPDATE t_club_club SET intro=#{intro}, contact=#{contact} WHERE id=#{id}")
    int updateProfile(@Param("id") long id, @Param("intro") String intro, @Param("contact") String contact);

    @Update("""
        UPDATE t_club_club SET category=#{category}, intro=#{intro}, contact=#{contact},
        status='PENDING', valid_year=NULL WHERE id=#{id}
        """)
    int resubmit(@Param("id") long id, @Param("category") String category,
                 @Param("intro") String intro, @Param("contact") String contact);

    @Update("UPDATE t_club_club SET status=#{status}, valid_year=#{year} WHERE id=#{id}")
    int updateValidity(@Param("id") long id, @Param("status") String status, @Param("year") String year);

    @Select("""
        SELECT * FROM t_club_club WHERE status='ACTIVE' AND valid_year=#{year}
          AND LOCATE(#{keyword}, name)>0 ORDER BY id DESC LIMIT #{limit} OFFSET #{offset}
        """)
    List<Club> publicPage(@Param("year") String year, @Param("keyword") String keyword,
                        @Param("limit") int limit, @Param("offset") long offset);

    @Select("""
        SELECT COUNT(*) FROM t_club_club WHERE status='ACTIVE' AND valid_year=#{year}
          AND LOCATE(#{keyword}, name)>0
        """)
    long publicCount(@Param("year") String year, @Param("keyword") String keyword);

    @Select("SELECT * FROM t_club_club WHERE leader_id=#{owner} ORDER BY id DESC LIMIT #{limit} OFFSET #{offset}")
    List<Club> ownedPage(@Param("owner") long owner, @Param("limit") int limit, @Param("offset") long offset);

    @Select("SELECT COUNT(*) FROM t_club_club WHERE leader_id=#{owner}")
    long ownedCount(@Param("owner") long owner);

    @Select("""
        SELECT name FROM t_config_semester WHERE start_date<=#{today} AND end_date>=#{today}
        ORDER BY id LIMIT 2
        """)
    List<String> currentSemesterNames(@Param("today") java.time.LocalDate today);
}
