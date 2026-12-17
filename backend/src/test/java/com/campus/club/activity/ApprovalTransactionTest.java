package com.campus.club.activity;

import com.campus.club.activity.application.ActivityService;
import com.campus.club.activity.dto.ActivityDtos.Decision;
import com.campus.club.auth.domain.UserRole;
import com.campus.club.club.application.SchoolYearService;
import com.campus.club.common.exception.BusinessException;
import com.campus.club.common.service.BusinessEventService;
import com.campus.club.security.Actor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

/** Separate committed fixtures and transactions. Run against a disposable test database. */
@EnabledIfEnvironmentVariable(named="S11_ISOLATED",matches="true")
@SpringBootTest(properties="ACTIVITY_CODE_KEY=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
class ApprovalTransactionTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired TransactionTemplate tx;
    @Autowired ActivityService service;
    @MockitoBean SchoolYearService years;
    @MockitoSpyBean BusinessEventService events;
    record Fixture(List<Long> clubs,long venue,List<Long> activities) {}
    private long id(String sql,Object... args){return Objects.requireNonNull(jdbc.queryForObject(sql,Long.class,args));}
    private Fixture fixture(int count){
        assertTrue(jdbc.queryForObject("SELECT DATABASE()",String.class).startsWith("club_activity_s11_test_"),"Use an isolated S11 test schema");
        when(years.currentYear()).thenReturn("2026-2027");
        return Objects.requireNonNull(tx.execute(s->{
            String key="S11_TX_"+UUID.randomUUID();
            jdbc.update("INSERT INTO t_venue_venue(name,capacity,is_open) VALUES(?,50,1)",key);
            long venue=id("SELECT id FROM t_venue_venue WHERE name=?",key);
            var start=LocalDateTime.now(ZoneId.of("Asia/Shanghai")).plusDays(5).withNano(0);
            var end=start.plusHours(1);var ids=new ArrayList<Long>();var clubs=new ArrayList<Long>();
            for(int i=0;i<count;i++){
                String title=key+"_"+i;
                jdbc.update("INSERT INTO t_club_club(name,category,intro,leader_id,valid_year,status) VALUES(?,'科技','S11 fixture',?,'2026-2027','ACTIVE')",title,2+i);
                long club=id("SELECT id FROM t_club_club WHERE name=?",title);clubs.add(club);
                jdbc.update("INSERT INTO t_activity_activity(club_id,title,type,description,reg_start,reg_end,start_at,end_at,check_start,check_end,capacity,points,status) VALUES(?,?,'科技','S11 fixture',?,?,?,?,?,?,20,2,'PENDING')",club,title,start.minusDays(2),start.minusDays(1),start,end,start,end);
                long a=id("SELECT id FROM t_activity_activity WHERE title=?",title);ids.add(a);
                jdbc.update("INSERT INTO t_venue_booking(activity_id,venue_id,start_at,end_at,status) VALUES(?,?,?,?,'PENDING')",a,venue,start,end);
            }
            return new Fixture(List.copyOf(clubs),venue,List.copyOf(ids));
        }));
    }
    private String approve(long id){
        var ctx=SecurityContextHolder.createEmptyContext();
        ctx.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(new Actor(1,"ADMIN001","S11",UserRole.ADMIN),null,List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
        SecurityContextHolder.setContext(ctx);
        try{return service.decide(id,new Decision("APPROVED",null)).status();}
        catch(BusinessException e){return e.getErrorCode().getCode();}
        finally{SecurityContextHolder.clearContext();}
    }
    private void clean(Fixture f){tx.executeWithoutResult(s->{
        for(long a:f.activities()){
            jdbc.update("DELETE FROM t_message_message WHERE object_type='ACTIVITY' AND object_id=?",a);
            jdbc.update("DELETE FROM t_audit_log WHERE object_type='ACTIVITY' AND object_id=?",a);
            jdbc.update("DELETE FROM t_venue_booking WHERE activity_id=?",a);
            jdbc.update("DELETE FROM t_activity_activity WHERE id=?",a);
        }
        jdbc.update("DELETE FROM t_venue_venue WHERE id=?",f.venue());
        for(long club:f.clubs())jdbc.update("DELETE FROM t_club_club WHERE id=?",club);
    });}
    @Test void simultaneousApprovalsCannotDoubleBook() throws Exception {
        var f=fixture(2);var pool=Executors.newFixedThreadPool(2);var barrier=new CyclicBarrier(2);
        try{
            var jobs=new ArrayList<Future<String>>();
            for(long a:f.activities())jobs.add(pool.submit(()->{barrier.await(10,TimeUnit.SECONDS);return approve(a);}));
            var results=new ArrayList<String>();for(var j:jobs)results.add(j.get(45,TimeUnit.SECONDS));Collections.sort(results);
            assertEquals(List.of("E06","PUBLISHED"),results);
            assertEquals(1L,id("SELECT COUNT(*) FROM t_venue_booking WHERE venue_id=? AND status='CONFIRMED'",f.venue()));
            assertEquals(1L,id("SELECT COUNT(*) FROM t_activity_activity WHERE id IN (?,?) AND status='PUBLISHED'",f.activities().get(0),f.activities().get(1)));
            assertEquals(1L,id("SELECT COUNT(*) FROM t_activity_activity WHERE id IN (?,?) AND status='PENDING'",f.activities().get(0),f.activities().get(1)));
            assertEquals(1L,id("SELECT COUNT(*) FROM t_venue_booking WHERE venue_id=? AND status='PENDING'",f.venue()));
        }finally{pool.shutdownNow();if(pool.awaitTermination(45,TimeUnit.SECONDS))clean(f);else fail("Workers still running; inspect disposable DB before cleanup");}
    }
    @Test void auditFailureRollsBackApprovalBookingAndMessages(){
        var f=fixture(1);long a=f.activities().getFirst();
        try{
            BusinessEventService spy = AopTestUtils.getUltimateTargetObject(events);
            IllegalStateException injected = new IllegalStateException("S11 injected audit failure");
            doThrow(injected).when(spy).audit(eq(1L),eq("ACTIVITY_DECISION"),eq("ACTIVITY"),eq(a),any(LocalDateTime.class),eq("PUBLISHED"));
            IllegalStateException actual = assertThrows(IllegalStateException.class,()->approve(a));
            assertSame(injected, actual, "Approval must reach the injected audit failure");
            assertEquals(1L,id("SELECT COUNT(*) FROM t_activity_activity WHERE id=? AND status='PENDING' AND code_hash IS NULL AND code_cipher IS NULL",a));
            assertEquals(1L,id("SELECT COUNT(*) FROM t_venue_booking WHERE activity_id=? AND status='PENDING'",a));
            assertEquals(0L,id("SELECT COUNT(*) FROM t_message_message WHERE object_type='ACTIVITY' AND object_id=?",a));
            assertEquals(0L,id("SELECT COUNT(*) FROM t_audit_log WHERE object_type='ACTIVITY' AND object_id=?",a));
        }finally{clean(f);}
    }
}
