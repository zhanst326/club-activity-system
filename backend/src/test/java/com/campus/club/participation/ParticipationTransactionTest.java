package com.campus.club.participation;
import com.campus.club.auth.domain.UserRole;
import com.campus.club.common.constant.ErrorCode;
import com.campus.club.common.exception.BusinessException;
import com.campus.club.common.service.BusinessEventService;
import com.campus.club.participation.application.ParticipationService;
import com.campus.club.security.Actor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Supplier;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doThrow;
/** Real separate transactions on local MySQL. Only rows with newly generated fixture IDs are cleaned up. */
@SpringBootTest(properties="ACTIVITY_CODE_KEY=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
class ParticipationTransactionTest {
 @Autowired JdbcTemplate jdbc; @Autowired TransactionTemplate tx; @Autowired ParticipationService service;
 @MockitoBean BusinessEventService events;
 private long fixture(boolean ended){return Objects.requireNonNull(tx.execute(status->{var t=LocalDateTime.now(ZoneId.of("Asia/Shanghai")).withNano(0);var start=ended?t.minusHours(3):t.plusHours(3);var end=start.plusHours(1);String title="S7_TX_"+UUID.randomUUID();jdbc.update("INSERT INTO t_activity_activity(club_id,title,type,description,reg_start,reg_end,start_at,end_at,check_start,check_end,capacity,points,status) VALUES(1,?,'科技','测试说明',?,?,?,?,?,?,1,2,'PUBLISHED')",title,start.minusDays(1),start.minusMinutes(30),start,end,start,end);long id=jdbc.queryForObject("SELECT id FROM t_activity_activity WHERE title=?",Long.class,title);if(ended){jdbc.update("INSERT INTO t_signup_registration(activity_id,user_id,registered_at,status) VALUES(?,4,?,'ACTIVE')",id,start.minusHours(1));long reg=jdbc.queryForObject("SELECT id FROM t_signup_registration WHERE activity_id=?",Long.class,id);jdbc.update("INSERT INTO t_signup_checkin(activity_id,user_id,registration_id,checked_at,valid) VALUES(?,4,?,?,1)",id,reg,start);}return id;}));}
 private void clean(long id){tx.executeWithoutResult(s->{jdbc.update("DELETE FROM t_message_message WHERE object_type='ACTIVITY' AND object_id=?",id);jdbc.update("DELETE FROM t_audit_log WHERE object_type='ACTIVITY' AND object_id=?",id);jdbc.update("DELETE FROM t_credit_record WHERE activity_id=?",id);jdbc.update("DELETE FROM t_signup_checkin WHERE activity_id=?",id);jdbc.update("DELETE FROM t_signup_registration WHERE activity_id=?",id);jdbc.update("DELETE FROM t_activity_activity WHERE id=? AND title LIKE 'S7_TX_%'",id);});}
 private <T> T as(long user,UserRole role,Supplier<T> action){var context=SecurityContextHolder.createEmptyContext();context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(new Actor(user,"TEST","模拟测试",role),null,List.of(new SimpleGrantedAuthority("ROLE_"+role.name()))));SecurityContextHolder.setContext(context);try{return action.get();}finally{SecurityContextHolder.clearContext();}}
 @Test void onlyOneStudentGetsLastSeat()throws Exception{long id=fixture(false);var pool=Executors.newFixedThreadPool(2);var ready=new CountDownLatch(2);var go=new CountDownLatch(1);try{List<Future<String>> futures=new ArrayList<>();for(long user:List.of(4L,5L)){futures.add(pool.submit(()->{ready.countDown();if(!go.await(10,TimeUnit.SECONDS))throw new IllegalStateException("barrier timeout");try{return as(user,UserRole.STUDENT,()->{service.register(id);return "OK";});}catch(BusinessException e){return e.getErrorCode().getCode();}}));}assertTrue(ready.await(10,TimeUnit.SECONDS));go.countDown();var results=new ArrayList<String>();for(var f:futures)results.add(f.get(30,TimeUnit.SECONDS));Collections.sort(results);assertEquals(List.of(ErrorCode.E07.getCode(),"OK"),results);assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM t_signup_registration WHERE activity_id=? AND status='ACTIVE'",Long.class,id));}finally{go.countDown();pool.shutdownNow();if(pool.awaitTermination(35,TimeUnit.SECONDS))clean(id);}}
 @Test void failureAfterCreditWriteRollsBackClosureAndCredit(){long id=fixture(true);try{doThrow(new IllegalStateException("S7 injected audit failure")).when(events).audit(eq(2L),eq("ACTIVITY_CLOSE"),eq("ACTIVITY"),eq(id),any(LocalDateTime.class),eq("ENDED"));assertThrows(IllegalStateException.class,()->as(2,UserRole.LEADER,()->service.close(id)));assertEquals("PUBLISHED",jdbc.queryForObject("SELECT status FROM t_activity_activity WHERE id=?",String.class,id));assertEquals(0L,jdbc.queryForObject("SELECT COUNT(*) FROM t_credit_record WHERE activity_id=?",Long.class,id));}finally{clean(id);}}
}
