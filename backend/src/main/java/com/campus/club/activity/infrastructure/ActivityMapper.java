package com.campus.club.activity.infrastructure;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.club.activity.domain.Activity;
import org.apache.ibatis.annotations.*;
import java.util.List;
import java.time.LocalDateTime;
import com.campus.club.activity.dto.ActivityDtos.ActivityInput;

@Mapper
public interface ActivityMapper extends BaseMapper<Activity> {
    @Select("SELECT * FROM t_activity_activity WHERE id=#{id} FOR UPDATE")
    Activity lock(@Param("id") long id);
    @Select("""
        SELECT a.* FROM t_activity_activity a JOIN t_club_club c ON c.id=a.club_id
        WHERE c.leader_id=#{owner} AND a.status IN ('DRAFT','REJECTED') ORDER BY a.id DESC LIMIT 100
        """)
    List<Activity> drafts(@Param("owner") long owner);

    @Update("""
        UPDATE t_activity_activity SET title=TRIM(#{in.title}),type=TRIM(#{in.type}),description=TRIM(#{in.description}),
        reg_start=#{in.regStart},reg_end=#{in.regEnd},start_at=#{in.startAt},end_at=#{in.endAt},check_start=#{in.checkStart},check_end=#{in.checkEnd},
        capacity=#{in.capacity},points=#{in.points},status=#{status},reviewer_id=NULL,reviewed_at=NULL,review_opinion=NULL
        WHERE id=#{id} AND status IN ('DRAFT','REJECTED')
        """)
    int saveDraft(@Param("id") long id,@Param("in") ActivityInput in,@Param("status") String status);
    @Update("""
        UPDATE t_activity_activity SET status=#{state},reviewer_id=#{reviewer},review_opinion=#{opinion,jdbcType=VARCHAR},reviewed_at=#{now},
        code_hash=#{hash,jdbcType=VARCHAR},code_cipher=#{cipher,jdbcType=VARCHAR} WHERE id=#{id} AND status='PENDING'
        """)
    int decide(@Param("id") long id,@Param("state") String state,@Param("reviewer") long reviewer,@Param("opinion") String opinion,
        @Param("now") LocalDateTime now,@Param("hash") String hash,@Param("cipher") String cipher);
    @Update("UPDATE t_activity_activity SET status='CANCELLED',code_hash=NULL,code_cipher=NULL WHERE id=#{id} AND status='PUBLISHED'")
    int cancel(@Param("id") long id);
}
