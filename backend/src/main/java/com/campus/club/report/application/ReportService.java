package com.campus.club.report.application;
import com.campus.club.auth.domain.UserRole;
import com.campus.club.common.constant.ErrorCode;
import com.campus.club.common.exception.BusinessException;
import com.campus.club.security.ActorContext;
import com.campus.club.report.dto.ReportDtos.*;
import com.campus.club.report.repository.ReportRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import java.math.*;
import java.util.*;
import java.util.function.Function;
@Service
public class ReportService {
    private final ReportRepository repo;
    private final ActorContext actors;
    public ReportService(ReportRepository repo,ActorContext actors){this.repo=repo;this.actors=actors;}
    private Long owner(){var actor=actors.requireRole(UserRole.ADMIN,UserRole.LEADER);return actor.role()==UserRole.LEADER?actor.id():null;}
    @Transactional(readOnly=true)
    public Options options(){Long owner=owner();return new Options(repo.semesters(),repo.clubs(owner),repo.types(owner));}
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Report query(Long semesterId,Long clubId,String type){
        Long owner=owner();
        if(semesterId!=null&&semesterId<=0||clubId!=null&&clubId<=0||type!=null&&type.length()>32)throw new BusinessException(ErrorCode.E02);
        if(semesterId!=null&&!repo.semesterExists(semesterId))throw new BusinessException(ErrorCode.E04);
        if(clubId!=null){Long actual=repo.clubOwner(clubId);if(actual==null)throw new BusinessException(ErrorCode.E04);if(owner!=null&&!owner.equals(actual))throw new BusinessException(ErrorCode.E03);}
        var filter=new Filters(semesterId,clubId,type==null||type.isBlank()?null:type.strip());
        var rows=repo.rows(filter,owner);
        return new Report(filter,aggregate(rows),rows,groups(rows,r->String.valueOf(r.clubId()),Item::clubName),groups(rows,Item::type,Item::type),groups(rows,r->String.valueOf(r.semesterId()),r->r.semesterName()==null?"未配置学期":r.semesterName()));
    }
    public static Metrics aggregate(List<Item> items){long reg=0,check=0,points=0,n=0,score=0;for(var row:items){var m=row.metrics();reg+=m.registrationCount();check+=m.checkinCount();points+=m.netPoints();n+=m.reviewCount();score+=m.ratingSum();}return new Metrics(items.size(),reg,check,points,n,score,n==0?null:BigDecimal.valueOf(score).divide(BigDecimal.valueOf(n),2,RoundingMode.HALF_UP));}
    private List<Group> groups(List<Item> items,Function<Item,String> key,Function<Item,String> name){var map=new LinkedHashMap<String,List<Item>>();for(var item:items)map.computeIfAbsent(key.apply(item),k->new ArrayList<>()).add(item);return map.entrySet().stream().map(e->new Group(e.getKey(),name.apply(e.getValue().getFirst()),aggregate(e.getValue()))).toList();}
}
