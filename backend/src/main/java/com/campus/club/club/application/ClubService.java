package com.campus.club.club.application;

import com.campus.club.auth.domain.UserRole;
import com.campus.club.club.domain.Club;
import com.campus.club.club.domain.ClubReview;
import com.campus.club.club.dto.ClubDtos.*;
import com.campus.club.club.repository.ClubRepository;
import com.campus.club.common.constant.ErrorCode;
import com.campus.club.common.exception.BusinessException;
import com.campus.club.common.service.BusinessEventService;
import com.campus.club.security.Actor;
import com.campus.club.security.ActorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;

/** C-16; BR-01, BR-02; IF-04~09, IF-35. */
@Service
public class ClubService {
    private static final ZoneId ZONE=ZoneId.of("Asia/Shanghai");
    private final ClubRepository repository;
    private final ActorContext actors;
    private final SchoolYearService years;
    private final BusinessEventService events;
    public ClubService(ClubRepository repository,ActorContext actors,SchoolYearService years,BusinessEventService events) {
        this.repository=repository; this.actors=actors; this.years=years; this.events=events;
    }
    private static BusinessException error(ErrorCode code,String message) { return new BusinessException(code,message); }
    private static LocalDateTime now() { return LocalDateTime.now(ZONE); }
    private static Club requireClub(Club club) { if(club==null) throw new BusinessException(ErrorCode.E04); return club; }
    private static ClubReview requireReview(ClubReview review) { if(review==null) throw new BusinessException(ErrorCode.E04); return review; }
    private static String text(String value,int max) {
        if(value==null || value.isBlank() || value.strip().length()>max) throw error(ErrorCode.E02,"必填字段为空或超出长度限制");
        return value.strip();
    }
    private static String optional(String value,int max) {
        if(value==null || value.isBlank()) return null;
        return text(value,max);
    }
    private static long offset(int page,int size) {
        if(page<1 || page>100000 || size<1 || size>100) throw error(ErrorCode.E02,"分页参数非法");
        return (long)(page-1)*size;
    }
    private static boolean eligible(Club c,String year) { return "ACTIVE".equals(c.getStatus()) && year.equals(c.getValidYear()); }
    private static ClubView view(Club c,String year) {
        return new ClubView(c.getId(),c.getName(),c.getCategory(),c.getIntro(),c.getContact(),c.getValidYear(),c.getStatus(),eligible(c,year));
    }
    private ReviewView reviewView(ClubReview r) {
        Club c=requireClub(repository.find(r.getClubId()));
        return new ReviewView(r.getId(),r.getClubId(),c.getName(),r.getKind(),r.getSchoolYear(),r.getMaterials(),r.getStatus(),r.getOpinion(),r.getSubmittedAt(),r.getReviewedAt());
    }
    private ClubReview newReview(long clubId,String kind,String year,String materials,LocalDateTime now) {
        ClubReview r=new ClubReview(); r.setClubId(clubId); r.setKind(kind); r.setSchoolYear(year);
        r.setMaterials(materials); r.setStatus("PENDING"); r.setSubmittedAt(now); repository.insertReview(r); return r;
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Submission register(RegisterRequest input) {
        Actor actor=actors.requireRole(UserRole.LEADER);
        String year=years.currentYear(), name=text(input.name(),100), category=text(input.category(),32),
                intro=text(input.intro(),10000), contact=optional(input.contact(),128);
        Club club=repository.lockName(name);
        if(club!=null) {
            // Global unique name. Rejected registration may be resubmitted by its original owner only.
            if(!"REJECTED".equals(club.getStatus()) || club.getLeaderId()!=actor.id())
                throw error(ErrorCode.E02,"社团名称已被使用");
            repository.resubmit(club.getId(),category,intro,contact);
        } else {
            club=new Club(); club.setName(name); club.setCategory(category); club.setIntro(intro);
            club.setContact(contact); club.setLeaderId(actor.id()); club.setStatus("PENDING");
            try { repository.insert(club); }
            catch(DuplicateKeyException ex) { throw error(ErrorCode.E02,"社团名称已被使用"); }
        }
        String materials="名称："+name+"\n类别："+category+"\n简介："+intro+"\n联系方式："+Objects.toString(contact, "");
        ClubReview review=newReview(club.getId(),"REGISTER",year,materials,now());
        return new Submission(club.getId(),review.getId(),"PENDING");
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public ClubView update(long id,UpdateRequest input) {
        actors.requireRole(UserRole.LEADER);
        Club club=requireClub(repository.lock(id)); actors.requireClubLeader(club.getLeaderId());
        if(!"ACTIVE".equals(club.getStatus())) throw error(ErrorCode.E05,"仅已注册通过的社团可维护资料");
        repository.updateProfile(id,text(input.intro(),10000),optional(input.contact(),128));
        return view(requireClub(repository.find(id)),years.currentYear());
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Submission submitAnnual(long id,AnnualRequest input) {
        actors.requireRole(UserRole.LEADER);
        Club club=requireClub(repository.lock(id)); actors.requireClubLeader(club.getLeaderId());
        String year=years.currentYear();
        if(!year.equals(input.schoolYear())) throw error(ErrorCode.E02,"仅可提交当前配置学年的年审");
        if(!"ACTIVE".equals(club.getStatus())) throw error(ErrorCode.E05,"社团尚未注册通过");
        if(year.equals(club.getValidYear()) || repository.annualOpenOrApproved(id,year)>0)
            throw error(ErrorCode.E05,"该学年已有效或已有待审申请");
        ClubReview r=newReview(id,"ANNUAL",year,text(input.materials(),10000),now());
        return new Submission(id,r.getId(),r.getStatus());
    }

    @Transactional(isolation=Isolation.READ_COMMITTED)
    public DecisionResult decide(long reviewId,String kind,DecisionRequest input) {
        Actor actor=actors.requireRole(UserRole.ADMIN);
        // Read association first, then lock aggregate and re-read review under lock.
        ClubReview initial=requireReview(repository.findReview(reviewId));
        Club club=requireClub(repository.lock(initial.getClubId()));
        ClubReview review=requireReview(repository.lockReview(reviewId));
        if(!kind.equals(review.getKind())) throw new BusinessException(ErrorCode.E04);
        if(!"PENDING".equals(review.getStatus())) throw error(ErrorCode.E05,"申请已经处理");
        String decision=input.decision();
        if(!"APPROVED".equals(decision) && !"REJECTED".equals(decision)) throw error(ErrorCode.E02,"审核决定非法");
        String opinion=optional(input.opinion(),512);
        if("REJECTED".equals(decision) && opinion==null) throw error(ErrorCode.E02,"驳回必须填写原因");
        boolean approved="APPROVED".equals(decision), register="REGISTER".equals(kind);
        if(register && !"PENDING".equals(club.getStatus()) || !register && !"ACTIVE".equals(club.getStatus()))
            throw error(ErrorCode.E05,"社团状态与审核申请不匹配");
        if(approved && !years.currentYear().equals(review.getSchoolYear())) throw error(ErrorCode.E05,"申请学年已失效，请驳回后重新申请");
        LocalDateTime timestamp=now();
        if(repository.decide(reviewId,decision,actor.id(),opinion,timestamp)!=1) throw error(ErrorCode.E05,"申请已经处理");
        if(register) repository.updateValidity(club.getId(),approved?"ACTIVE":"REJECTED",approved?review.getSchoolYear():null);
        else if(approved) repository.updateValidity(club.getId(),"ACTIVE",review.getSchoolYear());
        String label=register?"注册":"年审";
        events.notify("CLUB_REVIEW:"+reviewId+":"+decision,club.getLeaderId(),club.getName()+label+(approved?"审核通过":"审核驳回："+opinion),"CLUB",club.getId(),timestamp);
        // 512-character DB result limit: preserve decision, truncate opinion only in audit summary.
        String summary=decision+(opinion==null?"":"："+opinion);
        if(summary.length()>512) summary=summary.substring(0,512);
        events.audit(actor.id(),"CLUB_"+kind+(approved?"_APPROVE":"_REJECT"),"CLUB",club.getId(),timestamp,summary);
        Club updated=requireClub(repository.find(club.getId()));
        return new DecisionResult(updated.getStatus(),updated.getValidYear(),decision);
    }

    @Transactional(readOnly=true)
    public Page<ClubView> publicClubs(String keyword,int page,int size) {
        actors.current(); String year=years.currentYear(); long offset=offset(page,size);
        String query=keyword==null?"":keyword.strip();
        if(query.length()>100) throw error(ErrorCode.E02,"搜索关键字过长");
        return new Page<>(repository.publicPage(year,query,size,offset).stream().map(c->view(c,year)).toList(),repository.publicCount(year,query),page,size);
    }
    @Transactional(readOnly=true)
    public ClubView publicDetail(long id) {
        actors.current(); String year=years.currentYear(); Club c=requireClub(repository.find(id));
        if(!eligible(c,year)) throw new BusinessException(ErrorCode.E04); return view(c,year);
    }
    @Transactional(readOnly=true)
    public Page<ClubView> myClubs(int page,int size) {
        long owner=actors.requireRole(UserRole.LEADER).id(); String year=years.currentYear();
        return new Page<>(repository.ownedPage(owner,size,offset(page,size)).stream().map(c->view(c,year)).toList(),repository.ownedCount(owner),page,size);
    }
    @Transactional(readOnly=true)
    public Page<ReviewView> myReviews(int page,int size) {
        long owner=actors.requireRole(UserRole.LEADER).id();
        return new Page<>(repository.ownedReviews(owner,size,offset(page,size)).stream().map(this::reviewView).toList(),repository.ownedReviewCount(owner),page,size);
    }
    @Transactional(readOnly=true)
    public Page<ReviewView> adminReviews(String status,int page,int size) {
        actors.requireRole(UserRole.ADMIN); String state=status==null || "ALL".equals(status)?"":status;
        if(!Set.of("","PENDING","APPROVED","REJECTED").contains(state)) throw error(ErrorCode.E02,"审核状态非法");
        return new Page<>(repository.adminReviews(state,size,offset(page,size)).stream().map(this::reviewView).toList(),repository.adminReviewCount(state),page,size);
    }
    public String currentYear() { actors.current(); return years.currentYear(); }

    /** IF-35. Internal check for a new activity. Caller must already be in a transaction. */
    @Transactional(propagation=org.springframework.transaction.annotation.Propagation.MANDATORY)
    public boolean checkEligibility(long clubId,String schoolYear) {
        Club club=requireClub(repository.lock(clubId));
        Actor actor=actors.requireRole(UserRole.LEADER,UserRole.ADMIN);
        if(actor.role()==UserRole.LEADER) actors.requireClubLeader(club.getLeaderId());
        return years.currentYear().equals(schoolYear) && eligible(club,schoolYear);
    }
}
