package com.campus.club.common.infrastructure;

import org.apache.ibatis.annotations.*;
import java.time.LocalDateTime;

@Mapper
public interface BusinessEventMapper {
    @Insert("""
        INSERT INTO t_message_message(event_id,recipient_id,content,object_type,object_id,created_at,is_read)
        VALUES(#{eventId},#{recipient},#{content},#{objectType},#{objectId},#{now},0)
        ON DUPLICATE KEY UPDATE id=id
        """)
    int message(@Param("eventId") String eventId,@Param("recipient") long recipient,
                @Param("content") String content,@Param("objectType") String objectType,
                @Param("objectId") long objectId,@Param("now") LocalDateTime now);

    @Insert("""
        INSERT INTO t_audit_log(operator_id,action,object_type,object_id,created_at,result)
        VALUES(#{operator},#{action},#{objectType},#{objectId},#{now},#{result})
        """)
    int audit(@Param("operator") long operator,@Param("action") String action,
              @Param("objectType") String objectType,@Param("objectId") long objectId,
              @Param("now") LocalDateTime now,@Param("result") String result);
}
