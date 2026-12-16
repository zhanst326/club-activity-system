package com.campus.club.activity.application;
import com.campus.club.activity.domain.Activity;
import com.campus.club.activity.dto.ActivityDtos.*;
import com.campus.club.activity.repository.ActivityRepository;
import com.campus.club.auth.domain.UserRole;
import com.campus.club.club.application.*;
import com.campus.club.club.repository.ClubRepository;
import com.campus.club.club.domain.Club;
import com.campus.club.common.constant.ErrorCode;
import com.campus.club.common.exception.BusinessException;
import com.campus.club.common.service.BusinessEventService;
import com.campus.club.participation.application.ActivityParticipationCancellation;
import com.campus.club.security.ActorContext;
import com.campus.club.venue.application.VenueService;
import com.campus.club.venue.repository.VenueRepository;
import com.campus.club.venue.domain.Booking;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.*;
import java.util.*;

/** C-17. All mutations lock activity first; approval joins IF-32 and IF-33 atomically. */
@Service
public class ActivityService {
    private final ActivityRepository repo; private final ActorContext actors; private final ClubRepository clubs;
    private final ClubService eligibility; private final SchoolYearService years; private final VenueService venues;
    private final VenueRepository venueRepo; private final BusinessEventService events; private final CheckCodeService codes;
    private final ActivityParticipationCancellation participation;
    public ActivityService(ActivityRepository repo,ActorContext actors,ClubRepository clubs,ClubService eligibility,SchoolYearService years,VenueService venues,VenueRepository venueRepo,BusinessEventService events,CheckCodeService codes,ActivityParticipationCancellation participation){this.repo=repo;this.actors=actors;this.clubs=clubs;this.eligibility=eligibility;this.years=years;this.venues=venues;this.venueRepo=venueRepo;this.events=events;this.codes=codes;this.participation=participation;}
    private static LocalDateTime now(){return LocalDateTime.now(ZoneId.of("Asia/Shanghai")).withNano(0);}
    private static BusinessException error(ErrorCode code,String message){return new BusinessException(code,message);}
    private static Activity require(Activity a){if(a==null)throw new BusinessException(ErrorCode.E04);return a;}
    private Club club(Activity a){Club c=clubs.find(a.getClubId());if(c==null)throw new BusinessException(ErrorCode.E04);return c;}
    private void owner(Activity a){actors.requireClubLeader(club(a).getLeaderId());}
    private void eligible(Activity a){if(!eligibility.checkEligibility(a.getClubId(),years.currentYear()))throw error(ErrorCode.E05,"社团当前学年资质无效");}
    private void editable(Activity a){if(!Set.of("DRAFT","REJECTED").contains(a.getStatus()))throw error(ErrorCode.E05,"仅草稿或已驳回活动可修改或提交");}
    private static void validate(ActivityInput in){
        if(!in.regStart().isAfter(now())||!in.regStart().isBefore(in.regEnd())||in.regEnd().isAfter(in.startAt())||!in.startAt().isBefore(in.endAt())||in.checkStart().isBefore(in.startAt())||!in.checkStart().isBefore(in.checkEnd())||in.checkEnd().isAfter(in.endAt())||List.of(in.regStart(),in.regEnd(),in.startAt(),in.endAt(),in.checkStart(),in.checkEnd()).stream().anyMatch(t->t.getNano()!=0))throw error(ErrorCode.E02,"报名、活动或签到时间非法（精确到秒）");
    }
    private void changed(int n){if(n!=1)throw error(ErrorCode.E05,"活动状态已改变，请刷新");}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Transition edit(long id,ActivityInput in){
        actors.requireRole(UserRole.LEADER);Activity a=require(repo.lock(id));owner(a);editable(a);eligible(a);validate(in);
        List<Booking> live=venueRepo.live(id);
        if(live.size()>1||live.stream().anyMatch(x->!"PENDING".equals(x.getStatus())))throw error(ErrorCode.E05,"预约状态异常");
        boolean release=!live.isEmpty()&&(!live.getFirst().getStartAt().equals(in.startAt())||!live.getFirst().getEndAt().equals(in.endAt()));
        if(release){Booking old=live.getFirst();venueRepo.lock(old.getVenueId());changed(venueRepo.transition(old.getId(),"PENDING","RELEASED"));}
        // Explicit draft editing returns a rejected activity to DRAFT; the prior rejection remains in audit/messages.
        changed(repo.saveDraft(id,in,"DRAFT"));return new Transition(id,"DRAFT",live.isEmpty()?null:release?"RELEASED":"PENDING");
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Transition submit(long id,ActivityInput in){
        actors.requireRole(UserRole.LEADER);Activity a=require(repo.lock(id));owner(a);editable(a);eligible(a);validate(in);
        List<Booking> live=venueRepo.live(id);
        if(in.bookingId()==null||live.size()!=1)throw error(ErrorCode.E05,"请先关联唯一待确认预约");
        Booking booking=live.getFirst();if(!Objects.equals(in.bookingId(),booking.getId())||!"PENDING".equals(booking.getStatus()))throw error(ErrorCode.E05,"预约不属于当前活动或状态非法");
        if(!booking.getStartAt().equals(in.startAt())||!booking.getEndAt().equals(in.endAt()))throw error(ErrorCode.E02,"活动时段与预约不一致，请重新预约");
        venueRepo.lock(booking.getVenueId());var available=venues.availability(booking.getVenueId(),in.startAt(),in.endAt(),in.capacity());
        if(!available.available())throw error(ErrorCode.E06,available.reason());
        changed(repo.saveDraft(id,in,"PENDING"));return new Transition(id,"PENDING","PENDING");
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Transition decide(long id,Decision input){
        long admin=actors.requireRole(UserRole.ADMIN).id();Activity a=require(repo.lock(id));if(!"PENDING".equals(a.getStatus()))throw error(ErrorCode.E05,"活动不在待审状态");
        String opinion=input.opinion()==null?null:input.opinion().strip();boolean approved="APPROVED".equals(input.decision());
        if(!approved&&(opinion==null||opinion.isBlank()))throw error(ErrorCode.E02,"驳回原因不能为空");
        long owner=club(a).getLeaderId();String next;String bookingStatus;LocalDateTime stamp=now();
        if(approved){
            if(!a.getRegStart().isAfter(stamp))throw error(ErrorCode.E05,"已到报名开始时间，不能批准");
            venues.confirmForActivity(id);var encoded=codes.generate(id);
            next="PUBLISHED";bookingStatus="CONFIRMED";
            changed(repo.decide(id,next,admin,opinion,stamp,encoded.hash(),encoded.cipher()));
            repo.publishNotices(id,a.getTitle(),stamp);
            events.notify("activity:"+id+":approved",owner,"活动审批通过："+a.getTitle(),"ACTIVITY",id,stamp);
        }else{
            venues.releaseForActivity(id,true);next="REJECTED";bookingStatus="REJECTED";
            changed(repo.decide(id,next,admin,opinion,stamp,null,null));
            events.notify("activity:"+id+":reject:"+UUID.randomUUID(),owner,"活动审批驳回："+a.getTitle()+"。原因："+opinion,"ACTIVITY",id,stamp);
        }
        events.audit(admin,"ACTIVITY_DECISION","ACTIVITY",id,stamp,next);return new Transition(id,next,bookingStatus);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Transition cancel(long id){
        long actor=actors.requireRole(UserRole.LEADER).id();Activity a=require(repo.lock(id));owner(a);
        if(!"PUBLISHED".equals(a.getStatus())||!a.getStartAt().isAfter(now()))throw error(ErrorCode.E05,"仅未开始的已发布活动可取消");
        venues.releaseForActivity(id,false);LocalDateTime stamp=now();participation.cancel(id,a.getTitle(),actor,stamp);changed(repo.cancel(id));
        events.notify("activity:"+id+":cancelled",actor,"活动已取消："+a.getTitle(),"ACTIVITY",id,stamp);
        events.audit(actor,"ACTIVITY_CANCEL","ACTIVITY",id,stamp,"CANCELLED");return new Transition(id,"CANCELLED","RELEASED");
    }
    private void page(int page,int size){if(page<1||page>100000||size<1||size>100)throw error(ErrorCode.E02,"分页参数非法");}
    public Page<ActivityView> browse(String type,LocalDate date,Long clubId,int page,int size){actors.current();page(page,size);if(type!=null&&type.length()>32||clubId!=null&&clubId<1)throw new BusinessException(ErrorCode.E02);return repo.page("PUBLIC",null,type,date,clubId,null,page,size);}
    public Page<ActivityView> mine(int page,int size){long owner=actors.requireRole(UserRole.LEADER).id();page(page,size);return repo.page("MINE",owner,null,null,null,null,page,size);}
    public Page<ActivityView> admin(String state,int page,int size){actors.requireRole(UserRole.ADMIN);page(page,size);if(state!=null&&!Set.of("PENDING","PUBLISHED","REJECTED","ENDED","CANCELLED").contains(state))throw new BusinessException(ErrorCode.E02);return repo.page("ADMIN",null,null,null,null,state,page,size);}
    public ActivityView detail(long id){actors.current();var a=repo.detail(id);if(a==null)throw new BusinessException(ErrorCode.E04);return a;}
    public ShareLink share(long id){var a=detail(id);if(!"PUBLISHED".equals(a.status()))throw error(ErrorCode.E05,"仅已发布活动可分享");return new ShareLink("/activity/"+id);}
    public CheckCode checkCode(long id){actors.requireRole(UserRole.LEADER);Activity a=require(repo.find(id));owner(a);if(!"PUBLISHED".equals(a.getStatus())||!now().isBefore(a.getEndAt())||a.getCodeCipher()==null)throw error(ErrorCode.E05,"当前活动不能读取签到码");return new CheckCode(codes.decrypt(id,a.getCodeCipher()));}
}
