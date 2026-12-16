package com.campus.club.participation.application;
import com.campus.club.activity.domain.Activity;
import com.campus.club.activity.infrastructure.ActivityMapper;
import com.campus.club.activity.application.CheckCodeService;
import com.campus.club.auth.domain.UserRole;
import com.campus.club.common.constant.ErrorCode;
import com.campus.club.common.exception.BusinessException;
import com.campus.club.common.service.BusinessEventService;
import com.campus.club.credit.application.CreditRecognitionService;
import com.campus.club.participation.dto.ParticipationDtos.*;
import com.campus.club.participation.repository.ParticipationRepository;
import com.campus.club.security.ActorContext;
import com.campus.club.venue.application.VenueService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.*;
import java.util.Set;
@Service
public class ParticipationService {
    private final ActivityMapper activities;private final ParticipationRepository repo;private final ActorContext actors;private final BusinessEventService events;private final VenueService venues;private final CheckCodeService codes;private final CheckAttemptLimiter limiter;private final CreditRecognitionService credits;
    public ParticipationService(ActivityMapper activities,ParticipationRepository repo,ActorContext actors,BusinessEventService events,VenueService venues,CheckCodeService codes,CheckAttemptLimiter limiter,CreditRecognitionService credits){this.activities=activities;this.repo=repo;this.actors=actors;this.events=events;this.venues=venues;this.codes=codes;this.limiter=limiter;this.credits=credits;}
    private static LocalDateTime now(){return LocalDateTime.now(ZoneId.of("Asia/Shanghai")).withNano(0);}
    private static BusinessException error(ErrorCode code,String message){return new BusinessException(code,message);}
    private Activity lock(long id){Activity a=activities.lock(id);if(a==null)throw new BusinessException(ErrorCode.E04);return a;}
    private Activity find(long id){Activity a=activities.selectById(id);if(a==null)throw new BusinessException(ErrorCode.E04);return a;}
    private long owner(Activity a){long owner=repo.owner(a.getClubId());actors.requireClubLeader(owner);return owner;}
    private static void published(Activity a){if(!"PUBLISHED".equals(a.getStatus()))throw error(ErrorCode.E05,"活动当前状态不允许操作");}
    private static void visible(Activity a){if(!Set.of("PUBLISHED","ENDED").contains(a.getStatus()))throw new BusinessException(ErrorCode.E04);}
    private static void beforeDeadline(Activity a,LocalDateTime t){published(a);if(!t.isBefore(a.getRegEnd()))throw error(ErrorCode.E05,"报名已截止");}
    private static void page(int page,int size){if(page<1||page>100000||size<1||size>100)throw new BusinessException(ErrorCode.E02);}
    private StudentState state(Activity a,long user){Long r=repo.active(a.getId(),user), c=repo.checkinId(a.getId(),user);return new StudentState(r!=null,c!=null,Math.max(0,a.getCapacity()-repo.count(a.getId())),r,c,c!=null?"CHECKED":r==null?"NONE":"ACTIVE");}
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public StudentState studentState(long id){long user=actors.requireRole(UserRole.STUDENT).id();Activity a=find(id);visible(a);return state(a,user);}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public StudentState register(long id){long user=actors.requireRole(UserRole.STUDENT).id();Activity a=lock(id);visible(a);var t=now();beforeDeadline(a,t);if(t.isBefore(a.getRegStart()))throw error(ErrorCode.E05,"报名尚未开始");if(repo.active(id,user)!=null)throw error(ErrorCode.E05,"请勿重复报名");if(repo.count(id)>=a.getCapacity())throw new BusinessException(ErrorCode.E07);long r=repo.register(id,user,t);events.notify("registration:"+r+":created",user,"报名成功："+a.getTitle(),"ACTIVITY",id,t);return state(a,user);}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public StudentState cancel(long registrationId){long user=actors.requireRole(UserRole.STUDENT).id();Long id=repo.registrationActivity(registrationId,user);if(id==null)throw new BusinessException(ErrorCode.E03);Activity a=lock(id);visible(a);var t=now();beforeDeadline(a,t);Long r=repo.active(id,user);if(r==null||r!=registrationId||repo.cancel(r,t)!=1)throw error(ErrorCode.E05,"不存在有效报名");events.notify("registration:"+r+":cancelled",user,"已取消报名："+a.getTitle(),"ACTIVITY",id,t);return new StudentState(false,false,Math.max(0,a.getCapacity()-repo.count(id)),r,null,"CANCELLED");}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public StudentState check(long id,String code){long user=actors.requireRole(UserRole.STUDENT).id();limiter.consume(user);Activity a=lock(id);visible(a);published(a);var t=now();if(t.isBefore(a.getCheckStart())||!t.isBefore(a.getCheckEnd()))throw error(ErrorCode.E05,"当前不在签到窗口");Long r=repo.active(id,user);if(r==null)throw error(ErrorCode.E05,"请先完成有效报名");if(repo.checked(id,user))throw error(ErrorCode.E05,"请勿重复签到");if(!codes.matches(code,a.getCodeHash()))throw error(ErrorCode.E02,"签到码错误");repo.check(id,user,r,t);return state(a,user);}
    public Page<Registration> mine(int p,int s){long user=actors.requireRole(UserRole.STUDENT).id();page(p,s);return repo.mine(user,p,s);}
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Page<Member> members(long id,int p,int s){page(p,s);owner(find(id));return repo.members(id,p,s);}
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public String csv(long id){owner(find(id));StringBuilder out=new StringBuilder("﻿报名ID,学号,姓名,报名时间,签到时间\r\n");for(var m:repo.allMembers(id)){out.append(cell(m.registrationId())).append(',').append(cell(m.studentNo())).append(',').append(cell(m.name())).append(',').append(cell(m.registeredAt())).append(',').append(cell(m.checkedAt())).append("\r\n");}return out.toString();}
    private static String cell(Object value){String s=value==null?"":value.toString();if(!s.isEmpty()&&("=+-@\t\r\n".indexOf(s.charAt(0))>=0||(!s.stripLeading().isEmpty()&&"=+-@".indexOf(s.stripLeading().charAt(0))>=0)))s="'"+s;return "\""+s.replace("\"","\"\"")+"\"";}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Quota requestQuota(long id,int next){Activity a=lock(id);long actor=owner(a);var t=now();beforeDeadline(a,t);if(next<1||next==a.getCapacity()||next<repo.count(id))throw error(ErrorCode.E02,"新名额必须合法且不低于有效报名人数");if(repo.pending(id))throw error(ErrorCode.E05,"已有待审批的名额调整");long q=repo.requestQuota(id,a.getCapacity(),next,t);events.audit(actor,"QUOTA_REQUEST","ACTIVITY",id,t,"PENDING");return repo.quota(q);}
    public Page<Quota> quotas(boolean admin,String status,int p,int s){page(p,s);Long owner=null;if(admin)actors.requireRole(UserRole.ADMIN);else owner=actors.requireRole(UserRole.LEADER).id();if(status!=null&&!status.isBlank()&&!Set.of("PENDING","APPROVED","REJECTED").contains(status))throw new BusinessException(ErrorCode.E02);return repo.quotas(owner,status,p,s);}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Quota decide(long qid,Decision d){long admin=actors.requireRole(UserRole.ADMIN).id();Quota q=repo.quota(qid);if(q==null)throw new BusinessException(ErrorCode.E04);Activity a=lock(q.activityId());q=repo.quota(qid);if(!"PENDING".equals(q.status()))throw error(ErrorCode.E05,"申请已处理");var t=now();String opinion=d.opinion()==null?null:d.opinion().trim();if("APPROVED".equals(d.decision())){beforeDeadline(a,t);if(q.oldCapacity()!=a.getCapacity())throw error(ErrorCode.E05,"活动名额已变化，请重新申请");if(q.newCapacity()<repo.count(a.getId()))throw error(ErrorCode.E06,"新名额低于有效报名人数");venues.checkCapacityForActivity(a.getId(),q.newCapacity());if(repo.capacity(a.getId(),q.newCapacity())!=1)throw new BusinessException(ErrorCode.E05);}else if(!"REJECTED".equals(d.decision())||opinion==null||opinion.isBlank())throw error(ErrorCode.E02,"驳回必须填写原因");if(repo.decision(qid,d.decision(),admin,opinion,t)!=1)throw new BusinessException(ErrorCode.E05);events.notify("quota:"+qid+":decision",repo.owner(a.getClubId()),"名额调整审批："+a.getTitle()+"，"+d.decision()+(opinion==null?"":"，"+opinion),"ACTIVITY",a.getId(),t);events.audit(admin,"QUOTA_DECISION","ACTIVITY",a.getId(),t,d.decision());return repo.quota(qid);}
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Summary summary(long id){Activity a=find(id);owner(a);return new Summary(id,a.getStatus(),repo.count(id),repo.eligible(id).size(),a.getPoints());}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Summary close(long id){Activity a=lock(id);long actor=owner(a);if("ENDED".equals(a.getStatus()))return new Summary(id,"ENDED",repo.count(id),repo.eligible(id).size(),a.getPoints());published(a);var t=now();if(t.isBefore(a.getEndAt()))throw error(ErrorCode.E05,"活动尚未结束");credits.recognize(a,t);if(repo.close(id,t)!=1)throw new BusinessException(ErrorCode.E05);events.audit(actor,"ACTIVITY_CLOSE","ACTIVITY",id,t,"ENDED");return new Summary(id,"ENDED",repo.count(id),repo.eligible(id).size(),a.getPoints());}
}
