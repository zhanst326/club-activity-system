package com.campus.club.credit;

import com.campus.club.auth.domain.UserRole;
import com.campus.club.security.Actor;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties="ACTIVITY_CODE_KEY=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@Transactional
class CreditIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    MockMvc mvc;
    long term;
    final LocalDateTime start=LocalDateTime.of(2001,3,10,14,0);
    @BeforeEach void setup(){
        mvc=MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String name="S8_"+UUID.randomUUID().toString().substring(0,20);
        jdbc.update("INSERT INTO t_config_semester(name,start_date,end_date) VALUES(?,?,?)",name,start.toLocalDate().minusDays(5),start.toLocalDate().plusDays(5));
        term=jdbc.queryForObject("SELECT id FROM t_config_semester WHERE name=?",Long.class,name);
    }
    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder req,long id,String account,UserRole role)throws Exception{
        var actor=new Actor(id,account,"模拟测试",role);var auth=UsernamePasswordAuthenticationToken.authenticated(actor,null,List.of(new SimpleGrantedAuthority("ROLE_"+role.name())));
        var bootstrap=mvc.perform(get("/api/session/csrf")).andExpect(status().isOk()).andReturn();Cookie cookie=bootstrap.getResponse().getCookie("XSRF-TOKEN");assertNotNull(cookie);
        String token=JsonPath.read(bootstrap.getResponse().getContentAsString(),"$.data.token");return req.with(authentication(auth)).cookie(cookie).header("X-XSRF-TOKEN",token);
    }
    private MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder req)throws Exception{return as(req,1,"ADMIN001",UserRole.ADMIN);}
    private MockHttpServletRequestBuilder student(MockHttpServletRequestBuilder req)throws Exception{return as(req,4,"STUDENT001",UserRole.STUDENT);}
    private long activity(int points,String status,LocalDateTime date){
        String title="S8_TEST_"+UUID.randomUUID();
        jdbc.update("INSERT INTO t_activity_activity(club_id,title,type,description,reg_start,reg_end,start_at,end_at,check_start,check_end,capacity,points,status,closed_at) VALUES(1,?,'科技','测试说明',?,?,?,?,?,?,?,?,?,?)",title,date.minusDays(1),date.minusHours(1),date,date.plusHours(1),date,date.plusHours(1),20,points,status,"ENDED".equals(status)?date.plusHours(2):null);
        return jdbc.queryForObject("SELECT id FROM t_activity_activity WHERE title=?",Long.class,title);
    }
    private void check(long id,long user){
        jdbc.update("INSERT INTO t_signup_registration(activity_id,user_id,registered_at,status) SELECT id,?,reg_start,'ACTIVE' FROM t_activity_activity WHERE id=?",user,id);
        long registration=jdbc.queryForObject("SELECT id FROM t_signup_registration WHERE activity_id=? AND user_id=? AND status='ACTIVE'",Long.class,id,user);
        jdbc.update("INSERT INTO t_signup_checkin(activity_id,user_id,registration_id,checked_at,valid) SELECT id,?,?,check_start,1 FROM t_activity_activity WHERE id=?",user,registration,id);
    }
    private long base(long id,long user,int points){
        jdbc.update("INSERT INTO t_credit_record(activity_id,user_id,points,kind,recognized_at) VALUES(?,?,?,'BASE',?)",id,user,points,LocalDateTime.of(2002,1,1,12,0));
        return jdbc.queryForObject("SELECT id FROM t_credit_record WHERE activity_id=? AND user_id=? AND kind='BASE'",Long.class,id,user);
    }
    private String body(long activity,long user,String kind,Long original,String reason){return "{\"activityId\":"+activity+",\"userId\":"+user+",\"kind\":\""+kind+"\",\"originalId\":"+original+",\"reason\":\""+reason+"\"}";}
    private ResultActions correction(long activity,long user,String kind,Long original,String reason)throws Exception{
        return mvc.perform(admin(post("/api/credits/corrections")).contentType(MediaType.APPLICATION_JSON).content(body(activity,user,kind,original,reason)));
    }
    private ResultActions mine()throws Exception{return mvc.perform(student(get("/api/me/credits").param("semesterId",String.valueOf(term))));}
    @Test void netByActivitySemesterAndSelfOnly()throws Exception{
        long a=activity(3,"ENDED",start),b=activity(2,"ENDED",start.plusDays(1)),outside=activity(8,"ENDED",start.minusDays(30));
        check(a,4);check(b,4);base(a,4,3);base(b,4,2);base(a,5,3);base(outside,4,8);
        mine().andExpect(status().isOk()).andExpect(jsonPath("$.data.netPoints").value(5)).andExpect(jsonPath("$.data.total").value(2));
        mvc.perform(student(get("/api/me/credits").param("semesterId",String.valueOf(term)).param("size","1").param("userId","5"))).andExpect(status().isOk()).andExpect(jsonPath("$.data.netPoints").value(5)).andExpect(jsonPath("$.data.items.length()").value(1));
    }
    @Test void emptyAndInvalidSemester()throws Exception{
        mine().andExpect(status().isOk()).andExpect(jsonPath("$.data.netPoints").value(0)).andExpect(jsonPath("$.data.total").value(0));
        mvc.perform(student(get("/api/me/credits").param("semesterId","-1"))).andExpect(status().isNotFound());
        mvc.perform(student(get("/api/me/credits").param("size","101"))).andExpect(status().isBadRequest());
    }
    @Test void reversalPreservesOriginalAndWritesAuditMessage()throws Exception{
        long a=activity(3,"ENDED",start);check(a,4);long original=base(a,4,3);
        var response=correction(a,4,"REVERSAL",original,"核对后冲正").andExpect(status().isOk()).andExpect(jsonPath("$.data.netPoints").value(0)).andReturn();
        Number id=JsonPath.read(response.getResponse().getContentAsString(),"$.data.recordId");
        assertEquals(3,jdbc.queryForObject("SELECT points FROM t_credit_record WHERE id=?",Integer.class,original));
        assertEquals(-3,jdbc.queryForObject("SELECT points FROM t_credit_record WHERE original_id=?",Integer.class,original));
        assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM t_audit_log WHERE object_type='CREDIT' AND object_id=? AND operator_id=1",Long.class,id.longValue()));
        assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM t_message_message WHERE event_id=? AND recipient_id=4",Long.class,"credit:correction:"+id.longValue()));
        mine().andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(2)).andExpect(jsonPath("$.data.netPoints").value(0));
        correction(a,4,"REVERSAL",original,"重复").andExpect(status().isConflict());
        correction(a,4,"SUPPLEMENT",null,"重复补记").andExpect(status().isConflict());
    }
    @Test void supplementRequiresEligibilityAndNeverAwarded()throws Exception{
        long a=activity(2,"ENDED",start);check(a,4);
        correction(a,5,"SUPPLEMENT",null,"无签到").andExpect(status().isConflict());
        correction(a,4,"SUPPLEMENT",null,"有效签到漏记").andExpect(status().isOk()).andExpect(jsonPath("$.data.netPoints").value(2));
        assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM t_credit_record WHERE activity_id=? AND user_id=4 AND kind='SUPPLEMENT' AND points=2",Long.class,a));
        correction(a,4,"SUPPLEMENT",null,"重复").andExpect(status().isConflict());
    }
    @Test void invalidCorrectionReasonTargetAndActivityState()throws Exception{
        long a=activity(2,"ENDED",start),b=activity(2,"PUBLISHED",start);long original=base(a,4,2);check(b,4);
        correction(a,4,"REVERSAL",original," ").andExpect(status().isBadRequest());
        correction(a,5,"REVERSAL",original,"错误用户").andExpect(status().isNotFound());
        correction(b,4,"SUPPLEMENT",null,"未结项").andExpect(status().isConflict());
        assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM t_credit_record WHERE activity_id=?",Long.class,a));
    }
    @Test void evidenceAndAccessControl()throws Exception{
        long a=activity(2,"ENDED",start);check(a,4);
        mvc.perform(admin(get("/api/credits/anomalies").param("activityId",String.valueOf(a)).param("studentNo","STUDENT001"))).andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1)).andExpect(jsonPath("$.data.items[0].eligible").value(true)).andExpect(jsonPath("$.data.items[0].approvedPoints").value(2));
        mvc.perform(student(get("/api/credits/anomalies"))).andExpect(status().isForbidden());
        mvc.perform(student(post("/api/credits/corrections")).contentType(MediaType.APPLICATION_JSON).content(body(a,4,"SUPPLEMENT",null,"越权"))).andExpect(status().isForbidden());
        mvc.perform(admin(get("/api/me/credits"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/me/credits")).andExpect(status().isUnauthorized());
    }
    @Test void cannotReverseReversalOrReferenceOriginalForSupplement()throws Exception{
        long a=activity(0,"ENDED",start);check(a,4);long original=base(a,4,0);
        correction(a,4,"SUPPLEMENT",original,"非法引用").andExpect(status().isBadRequest());
        correction(a,4,"REVERSAL",original,"零分纠错").andExpect(status().isOk());
        long reversal=jdbc.queryForObject("SELECT id FROM t_credit_record WHERE original_id=?",Long.class,original);
        correction(a,4,"REVERSAL",reversal,"不能冲正冲正记录").andExpect(status().isConflict());
    }
}
