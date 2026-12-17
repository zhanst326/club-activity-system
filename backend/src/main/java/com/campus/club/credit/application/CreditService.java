package com.campus.club.credit.application;

import com.campus.club.activity.infrastructure.ActivityMapper;
import com.campus.club.auth.domain.UserRole;
import com.campus.club.common.constant.ErrorCode;
import com.campus.club.common.exception.BusinessException;
import com.campus.club.common.service.BusinessEventService;
import com.campus.club.credit.dto.CreditDtos.*;
import com.campus.club.credit.repository.CreditRepository;
import com.campus.club.security.ActorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.*;
import java.util.List;

@Service
public class CreditService {
    private final CreditRepository repo;
    private final ActivityMapper activities;
    private final ActorContext actors;
    private final BusinessEventService events;
    public CreditService(CreditRepository repo,ActivityMapper activities,ActorContext actors,BusinessEventService events) {
        this.repo=repo;this.activities=activities;this.actors=actors;this.events=events;
    }
    private void paging(int page,int size){if(page<1||page>1000000||size<1||size>100)throw new BusinessException(ErrorCode.E02,"分页参数非法");}
    public List<Semester> semesters(){actors.requireRole(UserRole.STUDENT);return repo.semesters();}
    @Transactional(readOnly=true)
    public Summary mine(Long semesterId,int page,int size) {
        long user=actors.requireRole(UserRole.STUDENT).id();paging(page,size);
        Semester semester=semesterId==null?null:repo.semester(semesterId);
        if(semesterId!=null&&semester==null)throw new BusinessException(ErrorCode.E04);
        return repo.mine(user,semester,page,size);
    }
    @Transactional(readOnly=true)
    public Page<Evidence> anomalies(Long activityId,String studentNo,int page,int size) {
        actors.requireRole(UserRole.ADMIN);paging(page,size);
        if((activityId!=null&&activityId<=0)||(studentNo!=null&&studentNo.length()>32))throw new BusinessException(ErrorCode.E02);
        return repo.evidence(activityId,studentNo,page,size);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public CorrectionResult correct(CorrectionRequest request) {
        long admin=actors.requireRole(UserRole.ADMIN).id();
        if(request==null||request.activityId()==null||request.activityId()<=0||request.userId()==null||request.userId()<=0||request.reason()==null||request.reason().isBlank()||request.reason().length()>512)throw new BusinessException(ErrorCode.E02);
        // Same activity lock as S7 closure. Always acquire it before any original record lock.
        var activity=activities.lock(request.activityId());
        if(activity==null)throw new BusinessException(ErrorCode.E04);
        if(!"ENDED".equals(activity.getStatus()))throw new BusinessException(ErrorCode.E05,"只有已结项活动可以纠错");
        int points;Long originalId=request.originalId();
        if("SUPPLEMENT".equals(request.kind())) {
            if(originalId!=null)throw new BusinessException(ErrorCode.E02,"补记不允许引用原记录");
            if(!repo.eligible(request.activityId(),request.userId()))throw new BusinessException(ErrorCode.E05,"无有效签到证据，不能补记");
            if(repo.hasOriginal(request.activityId(),request.userId()))throw new BusinessException(ErrorCode.E05,"已有历史认定，不能重复补记");
            points=activity.getPoints();
        } else if("REVERSAL".equals(request.kind())) {
            if(originalId==null||originalId<=0)throw new BusinessException(ErrorCode.E02,"冲正必须指定原记录");
            var original=repo.original(originalId);
            if(original==null||original.activityId()!=request.activityId()||original.userId()!=request.userId())throw new BusinessException(ErrorCode.E04);
            if(!("BASE".equals(original.kind())||"SUPPLEMENT".equals(original.kind()))||repo.reversed(originalId))throw new BusinessException(ErrorCode.E05,"原记录不可冲正或已经冲正");
            points=-original.points();
        } else throw new BusinessException(ErrorCode.E02);
        var now=LocalDateTime.now(ZoneId.of("Asia/Shanghai")).withNano(0);
        long id;
        try {id=repo.append(request.activityId(),request.userId(),points,request.kind(),originalId,request.reason().trim(),now);}
        catch(DuplicateKeyException e){throw new BusinessException(ErrorCode.E05,"原记录已经冲正");}
        events.audit(admin,"CREDIT_CORRECTION","CREDIT",id,now,request.kind()+":"+points);
        events.notify("credit:correction:"+id,request.userId(),"活动积分已纠错："+activity.getTitle()+"，变动 "+points+" 分","ACTIVITY",activity.getId(),now);
        Semester semester=repo.semesterAt(activity.getStartAt().toLocalDate());
        return new CorrectionResult(id,repo.net(request.userId(),semester),semester==null?null:semester.id());
    }
}
