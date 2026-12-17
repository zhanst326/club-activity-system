package com.campus.club.report;
import com.campus.club.auth.domain.UserRole;
import com.campus.club.security.Actor;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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
class ReportIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    MockMvc mvc;
    final String type="RPT_"+UUID.randomUUID().toString().substring(0,20);
    final LocalDateTime date=LocalDateTime.of(2026,10,10,14,0);
    @BeforeEach void setup(){mvc=MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();}
    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder req,long id,String account,UserRole role){var actor=new Actor(id,account,"模拟测试",role);var auth=UsernamePasswordAuthenticationToken.authenticated(actor,null,List.of(new SimpleGrantedAuthority("ROLE_"+role.name())));return req.with(authentication(auth));}
    private MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder req){return as(req,1,"ADMIN001",UserRole.ADMIN);}
    private MockHttpServletRequestBuilder leader(MockHttpServletRequestBuilder req){return as(req,2,"LEADER001",UserRole.LEADER);}
    private long activity(long club,String status,LocalDateTime start){String title="RPT_TEST_"+UUID.randomUUID();jdbc.update("INSERT INTO t_activity_activity(club_id,title,type,description,reg_start,reg_end,start_at,end_at,check_start,check_end,capacity,points,status,closed_at) VALUES(?,?,?,'测试',?,?,?,?,?,?,?,?,?,?)",club,title,type,start.minusDays(1),start.minusHours(1),start,start.plusHours(1),start,start.plusHours(1),20,2,status,"ENDED".equals(status)?start.plusHours(2):null);return jdbc.queryForObject("SELECT id FROM t_activity_activity WHERE title=?",Long.class,title);}
    private void participate(long a,long user,boolean active,boolean valid){jdbc.update("INSERT INTO t_signup_registration(activity_id,user_id,registered_at,status,cancelled_at) VALUES(?,?,?,?,?)",a,user,date.minusDays(1),active?"ACTIVE":"CANCELLED",active?null:date.minusHours(2));if(active){long r=jdbc.queryForObject("SELECT id FROM t_signup_registration WHERE activity_id=? AND user_id=?",Long.class,a,user);jdbc.update("INSERT INTO t_signup_checkin(activity_id,user_id,registration_id,checked_at,valid) VALUES(?,?,?,?,?)",a,user,r,date,valid);}}
    private void review(long a,long user,int rating,boolean visible){jdbc.update("INSERT INTO t_feedback_review(activity_id,user_id,rating,comment,created_at,visible) VALUES(?,?,?,'测试评论',?,?)",a,user,rating,date.plusHours(3),visible);}
    private ResultActions query(MockHttpServletRequestBuilder req)throws Exception{return mvc.perform(req.param("type",type));}
    @Test void aggregatesWithoutFanoutAndWeightedRating()throws Exception{
        long a=activity(1,"ENDED",date),b=activity(1,"ENDED",date),ignored=activity(1,"PUBLISHED",date);
        participate(a,4,true,true);participate(a,5,true,true);participate(a,6,false,false);participate(b,4,true,true);participate(b,5,true,false);participate(ignored,4,true,true);
        review(a,4,5,true);review(a,5,4,false);review(b,4,2,true);
        jdbc.update("INSERT INTO t_credit_record(activity_id,user_id,points,kind,recognized_at) VALUES(?,4,2,'BASE',?),(?,5,2,'BASE',?),(?,4,2,'BASE',?)",a,date,a,date,b,date);
        long original=jdbc.queryForObject("SELECT id FROM t_credit_record WHERE activity_id=? AND user_id=4",Long.class,a);
        jdbc.update("INSERT INTO t_credit_record(activity_id,user_id,points,kind,original_id,recognized_at,reason) VALUES(?,4,-2,'REVERSAL',?,?,'测试')",a,original,date);
        query(admin(get("/api/reports"))).andExpect(status().isOk()).andExpect(jsonPath("$.data.metrics.activityCount").value(2)).andExpect(jsonPath("$.data.metrics.registrationCount").value(4)).andExpect(jsonPath("$.data.metrics.checkinCount").value(3)).andExpect(jsonPath("$.data.metrics.netPoints").value(4)).andExpect(jsonPath("$.data.metrics.reviewCount").value(3)).andExpect(jsonPath("$.data.metrics.avgRating").value(3.67)).andExpect(jsonPath("$.data.byClub[0].metrics.activityCount").value(2));
    }
    @Test void semesterByStartAndScope()throws Exception{activity(1,"ENDED",date);activity(1,"ENDED",LocalDateTime.of(2027,3,1,14,0));activity(2,"ENDED",date);query(admin(get("/api/reports")).param("semesterId","1").param("clubId","1")).andExpect(status().isOk()).andExpect(jsonPath("$.data.metrics.activityCount").value(1));query(leader(get("/api/reports"))).andExpect(status().isOk()).andExpect(jsonPath("$.data.metrics.activityCount").value(2));query(leader(get("/api/reports")).param("clubId","2")).andExpect(status().isForbidden());query(leader(get("/api/reports/export")).param("clubId","2")).andExpect(status().isForbidden());}
    @Test void emptyAndUnrated()throws Exception{query(admin(get("/api/reports"))).andExpect(status().isOk()).andExpect(jsonPath("$.data.metrics.activityCount").value(0)).andExpect(jsonPath("$.data.metrics.avgRating").value(org.hamcrest.Matchers.nullValue()));activity(1,"ENDED",date);query(admin(get("/api/reports"))).andExpect(status().isOk()).andExpect(jsonPath("$.data.metrics.reviewCount").value(0)).andExpect(jsonPath("$.data.metrics.avgRating").value(org.hamcrest.Matchers.nullValue()));}
    @Test void rejectUnauthorizedAndInvalidFilters()throws Exception{mvc.perform(get("/api/reports")).andExpect(status().isUnauthorized());mvc.perform(as(get("/api/reports"),4,"STUDENT001",UserRole.STUDENT)).andExpect(status().isForbidden());mvc.perform(as(get("/api/reports/export"),4,"STUDENT001",UserRole.STUDENT)).andExpect(status().isForbidden());mvc.perform(admin(get("/api/reports").param("semesterId","0"))).andExpect(status().isBadRequest());}
    @Test void csvMatchesPageWithoutStudentIdentity()throws Exception{long a=activity(1,"ENDED",date);participate(a,4,true,true);review(a,4,5,true);query(leader(get("/api/reports"))).andExpect(status().isOk()).andExpect(jsonPath("$.data.metrics.activityCount").value(1)).andExpect(jsonPath("$.data.metrics.avgRating").value(5.0));String csv=query(leader(get("/api/reports/export"))).andExpect(status().isOk()).andExpect(header().string("Content-Disposition","attachment; filename=club-report.csv")).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);assertTrue(csv.startsWith("\uFEFF"));assertTrue(csv.contains("\"总计\",\"当前筛选\",\"1\",\"1\",\"1\",\"0\",\"1\",\"5.00\""));assertFalse(csv.contains("STUDENT001"));assertFalse(csv.contains("测试评论"));assertTrue(csv.contains(type));}
    @Test void optionsScoped()throws Exception{mvc.perform(leader(get("/api/reports/options"))).andExpect(status().isOk()).andExpect(jsonPath("$.data.clubs[*].id",org.hamcrest.Matchers.hasItem(1))).andExpect(jsonPath("$.data.clubs[*].id",org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem(2))));}
}
