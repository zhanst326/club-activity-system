package com.campus.club.common.service;

import com.campus.club.common.infrastructure.BusinessEventMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;

/** Shared internal message/audit writer. Must join the caller's business transaction. */
@Service
@Transactional(propagation=Propagation.MANDATORY)
public class BusinessEventService {
    private final BusinessEventMapper mapper;
    public BusinessEventService(BusinessEventMapper mapper) { this.mapper=mapper; }
    public void notify(String eventId,long recipient,String content,String objectType,long objectId,LocalDateTime now) {
        mapper.message(eventId,recipient,content,objectType,objectId,now);
    }
    public void audit(long operator,String action,String objectType,long objectId,LocalDateTime now,String result) {
        mapper.audit(operator,action,objectType,objectId,now,result);
    }
}
