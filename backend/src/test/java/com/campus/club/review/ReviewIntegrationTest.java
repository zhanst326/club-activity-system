package com.campus.club.review;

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
class ReviewIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    MockMvc mvc;
    final LocalDateTime start=LocalDateTime.of(2001,3,10,14,0);
    @BeforeEach void setup(){mvc=MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();}
    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder req,long id,String account,UserRole role)throws Exception{
        var actor=new Actor(id,account,"模拟测试",role);var auth=UsernamePasswordAuthenticationToken.authenticated(actor,null,List.of(new SimpleGrantedAuthority("ROLE_"+role.name())));
        var bootstrap=mvc.perform(get("/api/session/csrf")).andExpect(status().isOk()).andReturn();Cookie cookie=bootstrap.getResponse().getCookie("XSRF-TOKEN");assertNotNull(cookie);
        String token=JsonPath.read(bootstrap.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8),"$.data.token");return req.with(authentication(auth)).cookie(cookie).header("X-XSRF-TOKEN",token);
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

    private MockHttpServletRequestBuilder leader(MockHttpServletRequestBuilder req)throws Exception{return as(req,2,"LEADER001",UserRole.LEADER);}
    private ResultActions submit(long id,long user,int rating,String comment)throws Exception{
        String body="{\"rating\":"+rating+",\"comment\":\""+comment+"\"}";
        return mvc.perform(as(post("/api/activities/"+id+"/reviews"),user,user==4?"STUDENT001":"STUDENT002",UserRole.STUDENT).contentType(MediaType.APPLICATION_JSON).content(body));
    }
    private ResultActions feedback(long id)throws Exception{return mvc.perform(leader(get("/api/activities/"+id+"/reviews")));}
    private long reviewId(long a,long user){return jdbc.queryForObject("SELECT id FROM t_feedback_review WHERE activity_id=? AND user_id=?",Long.class,a,user);}
    @Test void submitOnceAndNoCreditChange()throws Exception{
        long a=activity(2,"ENDED",start);check(a,4);
        jdbc.update("INSERT INTO t_credit_record(activity_id,user_id,points,kind,recognized_at) VALUES(?,4,2,'BASE',?)",a,start.plusHours(2));
        submit(a,4,5,"很有收获").andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("SUBMITTED"));
        submit(a,4,4,"重复").andExpect(status().isConflict());
        mvc.perform(student(get("/api/activities/"+a+"/reviews/mine"))).andExpect(status().isOk()).andExpect(jsonPath("$.data.rating").value(5));
        assertEquals(2,jdbc.queryForObject("SELECT SUM(points) FROM t_credit_record WHERE activity_id=?",Integer.class,a));
    }
    @Test void rejectsUnqualifiedAndUnclosed()throws Exception{
        long a=activity(2,"ENDED",start),b=activity(2,"PUBLISHED",start);check(b,4);
        submit(a,4,5,"未签到").andExpect(status().isConflict());
        submit(b,4,5,"未结项").andExpect(status().isConflict());
        assertEquals(0L,jdbc.queryForObject("SELECT COUNT(*) FROM t_feedback_review WHERE activity_id IN (?,?)",Long.class,a,b));
    }
    @Test void validatesRatingAndOptionalComment()throws Exception{
        long a=activity(2,"ENDED",start);check(a,4);
        submit(a,4,0,"").andExpect(status().isBadRequest());submit(a,4,6,"").andExpect(status().isBadRequest());
        submit(a,4,4,"x".repeat(1001)).andExpect(status().isBadRequest());
        mvc.perform(student(post("/api/activities/"+a+"/reviews")).contentType(MediaType.APPLICATION_JSON).content("{\"rating\":4}" )).andExpect(status().isOk());
        assertNull(jdbc.queryForObject("SELECT comment FROM t_feedback_review WHERE activity_id=?",String.class,a));
        feedback(a).andExpect(status().isOk()).andExpect(jsonPath("$.data.count").value(1)).andExpect(jsonPath("$.data.commentTotal").value(0));
    }
    @Test void averagesAndMasksKnownIdentity()throws Exception{
        long a=activity(2,"ENDED",start);check(a,4);check(a,5);
        submit(a,4,4,"STUDENT001 模拟学生甲，建议增加互动").andExpect(status().isOk());
        submit(a,5,5,"体验很好").andExpect(status().isOk());
        var res=feedback(a).andExpect(status().isOk()).andExpect(jsonPath("$.data.avg").value(4.5)).andExpect(jsonPath("$.data.count").value(2)).andExpect(jsonPath("$.data.maskedComments.length()").value(2)).andReturn();
        String body=res.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);assertFalse(body.contains("STUDENT001"));assertFalse(body.contains("模拟学生甲"));assertFalse(body.contains("userId"));assertFalse(body.contains("studentNo"));assertTrue(body.contains("[已脱敏]"));
    }
    @Test void hideKeepsRatingOriginalAndAudit()throws Exception{
        long a=activity(2,"ENDED",start);check(a,4);check(a,5);submit(a,4,4,"待隐藏").andExpect(status().isOk());submit(a,5,5,"正常").andExpect(status().isOk());long id=reviewId(a,4);
        String url="/api/reviews/"+id+"/visibility";
        for(int i=0;i<2;i++)mvc.perform(admin(patch(url)).contentType(MediaType.APPLICATION_JSON).content("{\"visible\":false}")).andExpect(status().isOk());
        var res=feedback(a).andExpect(status().isOk()).andExpect(jsonPath("$.data.avg").value(4.5)).andExpect(jsonPath("$.data.count").value(2)).andExpect(jsonPath("$.data.commentTotal").value(1)).andReturn();assertFalse(res.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8).contains("待隐藏"));
        assertEquals("待隐藏",jdbc.queryForObject("SELECT comment FROM t_feedback_review WHERE id=?",String.class,id));
        assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM t_audit_log WHERE action='REVIEW_HIDE' AND object_type='REVIEW' AND object_id=?",Long.class,id));
        mvc.perform(admin(get("/api/activities/"+a+"/reviews"))).andExpect(status().isOk()).andExpect(jsonPath("$.data.commentTotal").value(2));
        mvc.perform(admin(patch(url)).contentType(MediaType.APPLICATION_JSON).content("{\"visible\":true}")).andExpect(status().isBadRequest());
    }
    @Test void accessControlAndCsrf()throws Exception{
        long a=activity(2,"ENDED",start);check(a,4);submit(a,4,4,"评论").andExpect(status().isOk());long id=reviewId(a,4);
        mvc.perform(as(get("/api/activities/"+a+"/reviews"),3,"LEADER002",UserRole.LEADER)).andExpect(status().isForbidden());
        mvc.perform(student(get("/api/activities/"+a+"/reviews"))).andExpect(status().isForbidden());
        mvc.perform(leader(patch("/api/reviews/"+id+"/visibility")).contentType(MediaType.APPLICATION_JSON).content("{\"visible\":false}")).andExpect(status().isForbidden());
        mvc.perform(get("/api/review-activities")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/activities/"+a+"/reviews").contentType(MediaType.APPLICATION_JSON).content("{\"rating\":5}")).andExpect(status().isForbidden());
    }
    @Test void emptyFeedbackAndScopedActivityOptions()throws Exception{
        long a=activity(2,"ENDED",start);check(a,4);long b=activity(2,"ENDED",start);
        feedback(a).andExpect(status().isOk()).andExpect(jsonPath("$.data.count").value(0)).andExpect(jsonPath("$.data.avg").value(org.hamcrest.Matchers.nullValue()));
        var res=mvc.perform(student(get("/api/review-activities").param("size","100"))).andExpect(status().isOk()).andReturn();
        List<Number> ids=JsonPath.read(res.getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8),"$.data.items[*].id");assertTrue(ids.stream().anyMatch(x->x.longValue()==a));assertFalse(ids.stream().anyMatch(x->x.longValue()==b));
        mvc.perform(student(get("/api/review-activities").param("page","0"))).andExpect(status().isBadRequest());
    }
}
