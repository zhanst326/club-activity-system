package com.campus.club.credit.application;
import com.campus.club.activity.domain.Activity;
import com.campus.club.common.service.BusinessEventService;
import com.campus.club.participation.repository.ParticipationRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.LocalDateTime;
/** IF-24. Caller must hold activity row lock; joins the close transaction. */
@Service
public class CreditRecognitionService {
    private final JdbcTemplate jdbc;private final ParticipationRepository repo;private final BusinessEventService events;
    public CreditRecognitionService(JdbcTemplate jdbc,ParticipationRepository repo,BusinessEventService events){this.jdbc=jdbc;this.repo=repo;this.events=events;}
    @Transactional(propagation=Propagation.MANDATORY)
    public int recognize(Activity activity,LocalDateTime now){int count=0;long id=activity.getId();
        for(long user:repo.eligible(id)){
            long exists=jdbc.queryForObject("SELECT COUNT(*) FROM t_credit_record WHERE activity_id=? AND user_id=? AND kind IN ('BASE','SUPPLEMENT')",Long.class,id,user);
            if(exists>0)continue;
            jdbc.update("INSERT INTO t_credit_record(activity_id,user_id,points,kind,recognized_at) VALUES(?,?,?,'BASE',?)",id,user,activity.getPoints(),now);
            events.notify("credit:"+id+":base",user,"活动积分已认定："+activity.getTitle()+"，"+activity.getPoints()+"分","ACTIVITY",id,now);count++;
        }return count;
    }
}
