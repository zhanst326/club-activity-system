package com.campus.club.activity.infrastructure;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.club.activity.domain.Activity;
import org.apache.ibatis.annotations.*;
import java.util.List;

@Mapper
public interface ActivityMapper extends BaseMapper<Activity> {
    @Select("SELECT * FROM t_activity_activity WHERE id=#{id} FOR UPDATE")
    Activity lock(@Param("id") long id);
    @Select("""
        SELECT a.* FROM t_activity_activity a JOIN t_club_club c ON c.id=a.club_id
        WHERE c.leader_id=#{owner} AND a.status IN ('DRAFT','REJECTED') ORDER BY a.id DESC LIMIT 100
        """)
    List<Activity> drafts(@Param("owner") long owner);
}
