package com.campus.club.review.application;

import com.campus.club.auth.domain.UserRole;
import com.campus.club.common.constant.ErrorCode;
import com.campus.club.common.exception.BusinessException;
import com.campus.club.common.service.BusinessEventService;
import com.campus.club.review.dto.ReviewDtos.*;
import com.campus.club.review.repository.ReviewRepository;
import com.campus.club.review.repository.ReviewRepository.ActivityInfo;
import com.campus.club.security.ActorContext;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class ReviewService {
    private final ReviewRepository repo;
    private final ActorContext actors;
    private final BusinessEventService events;
    public ReviewService(ReviewRepository repo,ActorContext actors,BusinessEventService events){this.repo=repo;this.actors=actors;this.events=events;}
    private BusinessException error(ErrorCode code,String message){return new BusinessException(code,message);}
    private ActivityInfo activity(long id,boolean lock){return repo.activity(id,lock).orElseThrow(()->new BusinessException(ErrorCode.E04));}
    private void ended(ActivityInfo a){if(!"ENDED".equals(a.status()))throw error(ErrorCode.E05,"活动尚未结项");}
    private void page(int page,int size){if(page<1||size<1||size>100)throw error(ErrorCode.E02,"分页参数非法");}
    @Transactional(readOnly=true)
    public Page<ActivityOption> activities(int page,int size){var actor=actors.requireRole(UserRole.STUDENT,UserRole.LEADER,UserRole.ADMIN);page(page,size);return repo.activities(actor.role().name(),actor.id(),page,size);}
    @Transactional(readOnly=true)
    public OwnReview own(long id){var actor=actors.requireRole(UserRole.STUDENT);ended(activity(id,false));if(!repo.eligible(id,actor.id()))throw error(ErrorCode.E05,"没有有效签到记录");return repo.own(id,actor.id()).orElse(null);}
    @Transactional
    public Submitted submit(long id,SubmitRequest request){
        var actor=actors.requireRole(UserRole.STUDENT);
        if(request.rating()==null||request.rating()<1||request.rating()>5||request.comment()!=null&&request.comment().length()>1000)throw error(ErrorCode.E02,"评分或评论长度非法");
        ended(activity(id,true));
        if(!repo.eligible(id,actor.id()))throw error(ErrorCode.E05,"仅有效签到学生可以评价");
        if(repo.own(id,actor.id()).isPresent())throw error(ErrorCode.E05,"该活动已评价");
        String comment=request.comment()==null||request.comment().isBlank()?null:request.comment().strip();
        try{return new Submitted(repo.insert(id,actor.id(),request.rating(),comment,LocalDateTime.now()),"SUBMITTED");}
        catch(DuplicateKeyException e){throw error(ErrorCode.E05,"该活动已评价");}
    }
    @Transactional(readOnly=true)
    public Feedback feedback(long id,int page,int size){
        var actor=actors.requireRole(UserRole.LEADER,UserRole.ADMIN);page(page,size);var a=activity(id,false);
        boolean admin=actor.role()==UserRole.ADMIN;
        if(!admin)actors.requireClubLeader(repo.owner(a.clubId()));
        ended(a);
        var stats=repo.stats(id);var rows=repo.comments(id,admin,page,size);
        List<String> terms=rows.isEmpty()?List.of():repo.identityTerms();
        var comments=rows.stream().map(r->new Comment(admin?r.id():null,r.rating(),mask(r.text(),terms),r.visible())).toList();
        return new Feedback(stats.avg(),stats.count(),comments,repo.commentCount(id,admin),page,size);
    }
    // Best-effort masking of known account/name strings and common email/number formats.
    static String mask(String text,List<String> terms){
        if(text==null)return null;
        for(String term:terms)text=Pattern.compile(Pattern.quote(term),Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE).matcher(text).replaceAll("[已脱敏]");
        return text.replaceAll("(?i)[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,}","[已脱敏]")
            .replaceAll("(?<!\\d)\\d{7,18}(?!\\d)","[已脱敏]");
    }
    @Transactional
    public VisibilityResult hide(long id,VisibilityRequest request){
        var actor=actors.requireRole(UserRole.ADMIN);
        if(!Boolean.FALSE.equals(request.visible()))throw error(ErrorCode.E02,"仅支持隐藏评论");
        var ref=repo.review(id,false).orElseThrow(()->new BusinessException(ErrorCode.E04));
        ended(activity(ref.activityId(),true));
        var current=repo.review(id,true).orElseThrow(()->new BusinessException(ErrorCode.E04));
        if(current.visible()){
            if(repo.hide(id)!=1)throw new BusinessException(ErrorCode.E08);
            events.audit(actor.id(),"REVIEW_HIDE","REVIEW",id,LocalDateTime.now(),"HIDDEN");
        }
        return new VisibilityResult(id,false);
    }
}
