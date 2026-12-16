package com.campus.club.participation.application;
import com.campus.club.participation.repository.ActivityCancellationRepository;
import com.campus.club.common.service.BusinessEventService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.LocalDateTime;

/** IF-34 cancellation branch. Caller owns the activity row lock and transaction. */
@Service
public class ActivityParticipationCancellation {
    private final ActivityCancellationRepository repo; private final BusinessEventService events;
    public ActivityParticipationCancellation(ActivityCancellationRepository repo,BusinessEventService events){this.repo=repo;this.events=events;}
    @Transactional(propagation=Propagation.MANDATORY)
    public void cancel(long activityId,String title,long actor,LocalDateTime now){
        var recipients=repo.activeParticipants(activityId);
        repo.cancelRegistrations(activityId,now);
        repo.rejectPendingQuota(activityId,now);
        for(long recipient:recipients)events.notify("activity:"+activityId+":cancelled",recipient,"活动已取消："+title,"ACTIVITY",activityId,now);
    }
}
