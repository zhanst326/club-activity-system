package com.campus.club.club.infrastructure;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.club.club.domain.ClubReview;
import org.apache.ibatis.annotations.*;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface ClubReviewMapper extends BaseMapper<ClubReview> {
    @Select("SELECT * FROM t_club_review WHERE id=#{id} FOR UPDATE")
    ClubReview lockById(@Param("id") long id);

    @Select("""
        SELECT COUNT(*) FROM t_club_review WHERE club_id=#{clubId} AND school_year=#{year}
          AND kind='ANNUAL' AND status IN ('PENDING','APPROVED')
        """)
    long annualOpenOrApproved(@Param("clubId") long clubId, @Param("year") String year);

    @Update("""
        UPDATE t_club_review SET status=#{status}, reviewer_id=#{reviewer}, opinion=#{opinion}, reviewed_at=#{now}
        WHERE id=#{id} AND status='PENDING'
        """)
    int decide(@Param("id") long id, @Param("status") String status, @Param("reviewer") long reviewer,
               @Param("opinion") String opinion, @Param("now") LocalDateTime now);

    @Select("""
        SELECT r.* FROM t_club_review r JOIN t_club_club c ON c.id=r.club_id
        WHERE c.leader_id=#{owner} ORDER BY r.id DESC LIMIT #{limit} OFFSET #{offset}
        """)
    List<ClubReview> ownedPage(@Param("owner") long owner, @Param("limit") int limit, @Param("offset") long offset);

    @Select("SELECT COUNT(*) FROM t_club_review r JOIN t_club_club c ON c.id=r.club_id WHERE c.leader_id=#{owner}")
    long ownedCount(@Param("owner") long owner);

    @Select("""
        SELECT * FROM t_club_review WHERE (#{state}='' OR status=#{state})
        ORDER BY id DESC LIMIT #{limit} OFFSET #{offset}
        """)
    List<ClubReview> adminPage(@Param("state") String state, @Param("limit") int limit, @Param("offset") long offset);

    @Select("SELECT COUNT(*) FROM t_club_review WHERE (#{state}='' OR status=#{state})")
    long adminCount(@Param("state") String state);
}
