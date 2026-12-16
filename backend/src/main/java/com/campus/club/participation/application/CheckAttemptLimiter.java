package com.campus.club.participation.application;
import com.campus.club.common.constant.ErrorCode;
import com.campus.club.common.exception.BusinessException;
import org.springframework.stereotype.Component;
import java.util.*;
/** Per-account local rate limit: at most 5 checks per rolling 60 seconds. */
@Component
public class CheckAttemptLimiter {
    private final Map<Long,ArrayDeque<Long>> attempts=new HashMap<>();
    public synchronized void consume(long user){long now=System.currentTimeMillis();long cutoff=now-60_000;
        attempts.values().removeIf(q->{while(!q.isEmpty()&&q.peekFirst()<=cutoff)q.removeFirst();return q.isEmpty();});
        var q=attempts.computeIfAbsent(user,k->new ArrayDeque<>());
        if(q.size()>=5)throw new BusinessException(ErrorCode.E05,"签到尝试过于频繁，请一分钟后重试");q.addLast(now);
    }
}
