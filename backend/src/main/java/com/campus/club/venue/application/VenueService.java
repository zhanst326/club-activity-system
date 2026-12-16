package com.campus.club.venue.application;

import com.campus.club.activity.domain.Activity;
import com.campus.club.auth.domain.UserRole;
import com.campus.club.club.application.ClubService;
import com.campus.club.club.application.SchoolYearService;
import com.campus.club.club.repository.ClubRepository;
import com.campus.club.common.constant.ErrorCode;
import com.campus.club.common.exception.BusinessException;
import com.campus.club.security.ActorContext;
import com.campus.club.venue.domain.*;
import com.campus.club.venue.dto.VenueDtos.*;
import com.campus.club.venue.repository.VenueRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.*;
import java.util.*;

/** C-19 / BR-04,05. Lock order for existing activity: activity, club (if needed), venue IDs ascending. */
@Service
public class VenueService {
    private final VenueRepository repo;
    private final ActorContext actors;
    private final ClubService clubs;
    private final ClubRepository clubRepo;
    private final SchoolYearService years;
    public VenueService(VenueRepository repo,ActorContext actors,ClubService clubs,ClubRepository clubRepo,SchoolYearService years){
        this.repo=repo;this.actors=actors;this.clubs=clubs;this.clubRepo=clubRepo;this.years=years;
    }
    private static BusinessException error(ErrorCode c,String m){return new BusinessException(c,m);}
    private static Venue require(Venue v){if(v==null)throw new BusinessException(ErrorCode.E04);return v;}
    private static Activity require(Activity a){if(a==null)throw new BusinessException(ErrorCode.E04);return a;}
    private static VenueView view(Venue v){return new VenueView(v.getId(),v.getName(),v.getCapacity(),Boolean.TRUE.equals(v.getIsOpen()));}
    private static BookingView view(Booking b){return new BookingView(b.getId(),b.getActivityId(),b.getVenueId(),b.getStartAt(),b.getEndAt(),b.getStatus());}
    private static String text(String s,int max){if(s==null||s.isBlank()||s.strip().length()>max)throw error(ErrorCode.E02,"字段为空或长度非法");return s.strip();}
    private static void interval(LocalDateTime start,LocalDateTime end,int capacity){
        if(start==null||end==null||!start.isBefore(end)||start.getNano()!=0||end.getNano()!=0||capacity<1)throw error(ErrorCode.E02,"时间区间或容量非法，时间精确到秒");
    }
    private void eligible(long clubId){if(!clubs.checkEligibility(clubId,years.currentYear()))throw error(ErrorCode.E05,"社团当前学年资质无效");}
    private void owner(Activity a){var c=clubRepo.find(a.getClubId());if(c==null)throw new BusinessException(ErrorCode.E04);actors.requireClubLeader(c.getLeaderId());}
    public Page<VenueView> list(int page,int size){
        actors.requireRole(UserRole.ADMIN,UserRole.LEADER);
        if(page<1||page>100000||size<1||size>100)throw error(ErrorCode.E02,"分页参数非法");
        return new Page<>(repo.page(size,(long)(page-1)*size).stream().map(VenueService::view).toList(),repo.count());
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public VenueView create(VenueInput in){
        actors.requireRole(UserRole.ADMIN);Venue v=new Venue();v.setName(text(in.name(),100));v.setCapacity(in.capacity());v.setIsOpen(in.isOpen());repo.insert(v);return view(v);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public VenueView update(long id,VenuePatch in){
        actors.requireRole(UserRole.ADMIN);Venue v=require(repo.lock(id));
        if(in.name()==null&&in.capacity()==null&&in.isOpen()==null)throw error(ErrorCode.E02,"至少提供一项修改");
        if(in.name()!=null)v.setName(text(in.name(),100));
        if(in.capacity()!=null){if(in.capacity()<repo.maxConfirmed(id))throw error(ErrorCode.E06,"容量不能低于已确认活动名额");v.setCapacity(in.capacity());}
        if(in.isOpen()!=null)v.setIsOpen(in.isOpen());repo.update(v);return view(v);
    }
    private Availability inspect(Venue v,LocalDateTime start,LocalDateTime end,int capacity,long exclude){
        if(!Boolean.TRUE.equals(v.getIsOpen()))return new Availability(false,"场地已关闭");
        if(capacity>v.getCapacity())return new Availability(false,"活动名额超过场地容量");
        if(repo.overlaps(v.getId(),start,end,exclude)>0)return new Availability(false,"与已确认预约时段重叠");
        return new Availability(true,"可预约（确认时仍需复检）");
    }
    public Availability availability(long id,LocalDateTime start,LocalDateTime end,int capacity){
        actors.requireRole(UserRole.ADMIN,UserRole.LEADER);interval(start,end,capacity);return inspect(require(repo.find(id)),start,end,capacity,0);
    }
    private Activity createDraft(DraftInput d){
        eligible(d.clubId());interval(d.startAt(),d.endAt(),d.capacity());interval(d.regStart(),d.regEnd(),1);interval(d.checkStart(),d.checkEnd(),1);
        if(d.regEnd().isAfter(d.startAt())||d.checkStart().isBefore(d.startAt())||d.checkEnd().isAfter(d.endAt())||!d.regStart().isAfter(LocalDateTime.now(ZoneId.of("Asia/Shanghai"))))throw error(ErrorCode.E02,"报名、活动或签到时序非法");
        Activity a=new Activity();a.setClubId(d.clubId());a.setTitle(text(d.title(),128));a.setType(text(d.type(),32));a.setDescription(text(d.description(),10000));
        a.setRegStart(d.regStart());a.setRegEnd(d.regEnd());a.setStartAt(d.startAt());a.setEndAt(d.endAt());a.setCheckStart(d.checkStart());a.setCheckEnd(d.checkEnd());a.setCapacity(d.capacity());a.setPoints(d.points());a.setStatus("DRAFT");repo.insertActivity(a);return a;
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public BookingView request(BookingInput in){
        actors.requireRole(UserRole.LEADER);
        if((in.activityId()==null)==(in.draft()==null))throw error(ErrorCode.E02,"请选择已有草稿或填写新草稿，不能同时提供");
        Activity a;
        if(in.activityId()!=null){a=require(repo.lockActivity(in.activityId()));owner(a);eligible(a.getClubId());
            if(!Set.of("DRAFT","REJECTED").contains(a.getStatus()))throw error(ErrorCode.E05,"仅草稿或驳回活动可申请预约");
        }else a=createDraft(in.draft());
        interval(in.startAt(),in.endAt(),a.getCapacity());
        if(!in.startAt().equals(a.getStartAt())||!in.endAt().equals(a.getEndAt()))throw error(ErrorCode.E02,"预约时段必须与活动起止一致");
        if(!a.getRegStart().isAfter(LocalDateTime.now(ZoneId.of("Asia/Shanghai"))))throw error(ErrorCode.E02,"报名开始时间已过，请先调整活动草稿");
        List<Booking> old=repo.live(a.getId());
        if(old.stream().anyMatch(b->!"PENDING".equals(b.getStatus())))throw error(ErrorCode.E05,"活动已有确认预约");
        SortedSet<Long> ids=new TreeSet<>();ids.add(in.venueId());old.forEach(b->ids.add(b.getVenueId()));
        Venue target=null;for(long id:ids){Venue v=require(repo.lock(id));if(id==in.venueId())target=v;}
        Availability result=inspect(target,in.startAt(),in.endAt(),a.getCapacity(),0);
        if(!result.available())throw error(ErrorCode.E06,result.reason());
        for(Booking b:old)transition(b,"RELEASED");
        Booking b=new Booking();b.setActivityId(a.getId());b.setVenueId(in.venueId());b.setStartAt(in.startAt());b.setEndAt(in.endAt());b.setStatus("PENDING");repo.insertBooking(b);return view(b);
    }
    private void transition(Booking b,String next){if(repo.transition(b.getId(),b.getStatus(),next)!=1)throw error(ErrorCode.E05,"预约状态已改变");}
    public List<DraftView> drafts(){long id=actors.requireRole(UserRole.LEADER).id();return repo.drafts(id).stream().map(a->new DraftView(a.getId(),a.getClubId(),a.getTitle(),a.getStatus(),a.getCapacity(),a.getStartAt(),a.getEndAt())).toList();}
    public List<BookingView> mine(){return repo.mine(actors.requireRole(UserRole.LEADER).id()).stream().map(VenueService::view).toList();}
    private Booking single(long activityId,String state){List<Booking> list=repo.live(activityId);if(list.size()!=1||!state.equals(list.getFirst().getStatus()))throw error(ErrorCode.E05,"活动缺少唯一有效预约");return list.getFirst();}
    /** IF-32: caller must use READ_COMMITTED and publish the activity in the same transaction. No HTTP mapping. */
    @Transactional(propagation=Propagation.MANDATORY)
    public BookingView confirmForActivity(long activityId){
        actors.requireRole(UserRole.ADMIN);Activity a=require(repo.lockActivity(activityId));
        if(!"PENDING".equals(a.getStatus())||!a.getRegStart().isAfter(LocalDateTime.now(ZoneId.of("Asia/Shanghai"))))throw error(ErrorCode.E05,"活动不可批准");
        eligible(a.getClubId());Booking b=single(activityId,"PENDING");Venue v=require(repo.lock(b.getVenueId()));
        if(!b.getStartAt().equals(a.getStartAt())||!b.getEndAt().equals(a.getEndAt()))throw error(ErrorCode.E05,"预约与活动时间不一致");
        Availability result=inspect(v,b.getStartAt(),b.getEndAt(),a.getCapacity(),b.getId());if(!result.available())throw error(ErrorCode.E06,result.reason());
        transition(b,"CONFIRMED");b.setStatus("CONFIRMED");return view(b);
    }
    /** IF-32: rejection/cancellation caller updates activity state in the same transaction. */
    @Transactional(propagation=Propagation.MANDATORY)
    public void releaseForActivity(long activityId,boolean rejection){
        var actor=actors.requireRole(UserRole.ADMIN,UserRole.LEADER);Activity a=require(repo.lockActivity(activityId));
        if(rejection){if(actor.role()!=UserRole.ADMIN||!"PENDING".equals(a.getStatus()))throw error(ErrorCode.E05,"不可驳回预约");}
        else{owner(a);if(!"PUBLISHED".equals(a.getStatus())||!a.getStartAt().isAfter(LocalDateTime.now(ZoneId.of("Asia/Shanghai"))))throw error(ErrorCode.E05,"不可取消预约");}
        Booking b=single(activityId,rejection?"PENDING":"CONFIRMED");require(repo.lock(b.getVenueId()));transition(b,rejection?"REJECTED":"RELEASED");
    }
    /** IF-32: caller must also check valid registration count under activity lock before updating capacity. */
    @Transactional(propagation=Propagation.MANDATORY)
    public void checkCapacityForActivity(long activityId,int capacity){
        actors.requireRole(UserRole.ADMIN);Activity a=require(repo.lockActivity(activityId));
        if(!"PUBLISHED".equals(a.getStatus())||capacity<1)throw error(ErrorCode.E05,"活动或名额状态非法");
        Booking b=single(activityId,"CONFIRMED");Venue v=require(repo.lock(b.getVenueId()));
        if(capacity>v.getCapacity())throw error(ErrorCode.E06,"名额超过场地容量");
    }
}
