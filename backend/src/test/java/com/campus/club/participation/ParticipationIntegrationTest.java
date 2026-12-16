package com.campus.club.participation;
import com.campus.club.activity.application.CheckCodeService;
import com.campus.club.auth.domain.UserRole;
import com.campus.club.club.application.SchoolYearService;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Test-only fixed key, no production key reuse; fixture rows roll back. */
@SpringBootTest(properties="ACTIVITY_CODE_KEY=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@Transactional
class ParticipationIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    @Autowired CheckCodeService codes;
    @MockitoBean SchoolYearService years;
    MockMvc mvc;
    @MockitoBean com.campus.club.participation.application.CheckAttemptLimiter limiter;
    record Fixture(long activity,long venue,String code) {}
    @BeforeEach void setup(){mvc=MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();when(years.currentYear()).thenReturn("2026-2027");jdbc.update("UPDATE t_club_club SET status='ACTIVE',valid_year='2026-2027' WHERE id=1");}
    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder req,long id,String account,UserRole role)throws Exception{
        var actor=new Actor(id,account,"模拟测试",role);var auth=UsernamePasswordAuthenticationToken.authenticated(actor,null,List.of(new SimpleGrantedAuthority("ROLE_"+role.name())));
        var bootstrap=mvc.perform(get("/api/session/csrf")).andExpect(status().isOk()).andReturn();Cookie cookie=bootstrap.getResponse().getCookie("XSRF-TOKEN");assertNotNull(cookie);
        String token=JsonPath.read(bootstrap.getResponse().getContentAsString(),"$.data.token");return req.with(authentication(auth)).cookie(cookie).header("X-XSRF-TOKEN",token);
    }
    private MockHttpServletRequestBuilder leader(MockHttpServletRequestBuilder r)throws Exception{return as(r,2,"LEADER001",UserRole.LEADER);}
    private MockHttpServletRequestBuilder otherLeader(MockHttpServletRequestBuilder r)throws Exception{return as(r,3,"LEADER002",UserRole.LEADER);}
    private MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder r)throws Exception{return as(r,1,"ADMIN001",UserRole.ADMIN);}
    private MockHttpServletRequestBuilder student(MockHttpServletRequestBuilder r)throws Exception{return as(r,4,"STUDENT001",UserRole.STUDENT);}
    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder r,String body){return r.contentType(MediaType.APPLICATION_JSON).content(body);}

    private Fixture fixture(String phase,int capacity){
        var t=LocalDateTime.now(ZoneId.of("Asia/Shanghai")).withNano(0);LocalDateTime start=switch(phase){case "CHECK"->t.minusMinutes(15);case "ENDED"->t.minusHours(3);case "FUTURE"->t.plusDays(3);default->t.plusHours(3);};var end=start.plusHours(1);var rs=phase.equals("FUTURE")?t.plusDays(1):start.minusDays(1);var re=start.minusMinutes(30);
        String title="S7_TEST_"+UUID.randomUUID();jdbc.update("INSERT INTO t_activity_activity(club_id,title,type,description,reg_start,reg_end,start_at,end_at,check_start,check_end,capacity,points,status) VALUES(1,?,'科技','测试说明',?,?,?,?,?,?,?,?, 'PUBLISHED')",title,rs,re,start,end,start,end,capacity,2);
        long id=jdbc.queryForObject("SELECT id FROM t_activity_activity WHERE title=?",Long.class,title);var encoded=codes.generate(id);jdbc.update("UPDATE t_activity_activity SET code_hash=?,code_cipher=? WHERE id=?",encoded.hash(),encoded.cipher(),id);
        String venue="S7_TEST_"+UUID.randomUUID();jdbc.update("INSERT INTO t_venue_venue(name,capacity,is_open) VALUES(?,50,1)",venue);long v=jdbc.queryForObject("SELECT id FROM t_venue_venue WHERE name=?",Long.class,venue);jdbc.update("INSERT INTO t_venue_booking(activity_id,venue_id,start_at,end_at,status) VALUES(?,?,?,?,'CONFIRMED')",id,v,start,end);return new Fixture(id,v,codes.decrypt(id,encoded.cipher()));
    }
    private long active(long id,long user){return jdbc.queryForObject("SELECT id FROM t_signup_registration WHERE activity_id=? AND user_id=? AND status='ACTIVE'",Long.class,id,user);}
    private void seedReg(long id,long user){jdbc.update("INSERT INTO t_signup_registration(activity_id,user_id,registered_at,status) SELECT id,?,reg_start,'ACTIVE' FROM t_activity_activity WHERE id=?",user,id);}
    private void seedCheck(long id,long user){jdbc.update("INSERT INTO t_signup_checkin(activity_id,user_id,registration_id,checked_at,valid) SELECT id,?,?,check_start,1 FROM t_activity_activity WHERE id=?",user,active(id,user),id);}
    private ResultActions reg(Fixture f,long user)throws Exception{return mvc.perform(as(post("/api/activities/{id}/registrations",f.activity()),user,String.format("STUDENT%03d",user-3),UserRole.STUDENT));}
    private ResultActions check(Fixture f,String code)throws Exception{return mvc.perform(json(student(post("/api/activities/{id}/checkins",f.activity())),"{\"code\":\""+code+"\"}"));}
    private long quota(Fixture f,int next)throws Exception{mvc.perform(json(leader(post("/api/activities/{id}/quota-requests",f.activity())),"{\"newCapacity\":"+next+"}")).andExpect(status().isOk());return jdbc.queryForObject("SELECT id FROM t_signup_quota_request WHERE activity_id=? AND status='PENDING'",Long.class,f.activity());}
    @Test void registrationDuplicateAndFull()throws Exception{var f=fixture("OPEN",1);reg(f,4).andExpect(status().isOk()).andExpect(jsonPath("$.data.remaining").value(0));reg(f,4).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("E05"));reg(f,5).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("E07"));assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM t_message_message WHERE object_type='ACTIVITY' AND object_id=? AND recipient_id=4",Long.class,f.activity()));}
    @Test void cancelThenRegisterAgainAndOldIdCannotCancelNew()throws Exception{var f=fixture("OPEN",2);reg(f,4).andExpect(status().isOk());long oldId=active(f.activity(),4);mvc.perform(student(post("/api/registrations/{id}/cancel",oldId))).andExpect(status().isOk()).andExpect(jsonPath("$.data.remaining").value(2));reg(f,4).andExpect(status().isOk());mvc.perform(student(post("/api/registrations/{id}/cancel",oldId))).andExpect(status().isConflict());assertNotEquals(oldId,active(f.activity(),4));}
    @Test void registrationWindowAndOwner()throws Exception{var f=fixture("FUTURE",2);reg(f,4).andExpect(status().isConflict());var g=fixture("CHECK",2);seedReg(g.activity(),4);reg(g,5).andExpect(status().isConflict());mvc.perform(student(post("/api/registrations/{id}/cancel",active(g.activity(),4)))).andExpect(status().isConflict());mvc.perform(as(post("/api/registrations/{id}/cancel",active(g.activity(),4)),5,"STUDENT002",UserRole.STUDENT)).andExpect(status().isForbidden());}
    @Test void rosterAndCsvOwnership()throws Exception{var f=fixture("OPEN",2);seedReg(f.activity(),4);mvc.perform(leader(get("/api/activities/{id}/registrations",f.activity()))).andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1));mvc.perform(leader(get("/api/activities/{id}/registrations/export",f.activity()))).andExpect(status().isOk()).andExpect(header().string("Content-Disposition","attachment; filename=registrations-"+f.activity()+".csv"));mvc.perform(otherLeader(get("/api/activities/{id}/registrations/export",f.activity()))).andExpect(status().isForbidden());}
    @Test void quotaApprovalAndRejection()throws Exception{var f=fixture("OPEN",2);long q=quota(f,3);assertEquals(2,jdbc.queryForObject("SELECT capacity FROM t_activity_activity WHERE id=?",Integer.class,f.activity()));mvc.perform(json(admin(post("/api/quota-requests/{id}/decision",q)),"{\"decision\":\"APPROVED\"}")).andExpect(status().isOk());assertEquals(3,jdbc.queryForObject("SELECT capacity FROM t_activity_activity WHERE id=?",Integer.class,f.activity()));long q2=quota(f,4);mvc.perform(json(admin(post("/api/quota-requests/{id}/decision",q2)),"{\"decision\":\"REJECTED\",\"opinion\":\"不调整\"}")).andExpect(status().isOk());assertEquals(3,jdbc.queryForObject("SELECT capacity FROM t_activity_activity WHERE id=?",Integer.class,f.activity()));}
    @Test void quotaCannotExceedVenue()throws Exception{var f=fixture("OPEN",2);long q=quota(f,51);mvc.perform(json(admin(post("/api/quota-requests/{id}/decision",q)),"{\"decision\":\"APPROVED\"}")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("E06"));assertEquals(2,jdbc.queryForObject("SELECT capacity FROM t_activity_activity WHERE id=?",Integer.class,f.activity()));}
    @Test void checkRequiresRegistrationCodeAndUnique()throws Exception{var f=fixture("CHECK",2);check(f,f.code()).andExpect(status().isConflict());seedReg(f.activity(),4);String wrong=f.code().equals("00000000")?"11111111":"00000000";check(f,wrong).andExpect(status().isBadRequest());check(f,f.code()).andExpect(status().isOk()).andExpect(jsonPath("$.data.checked").value(true));check(f,f.code()).andExpect(status().isConflict());}
    @Test void closeRecognizesOnlyEligibleAndIsIdempotent()throws Exception{var f=fixture("ENDED",2);seedReg(f.activity(),4);seedReg(f.activity(),5);seedCheck(f.activity(),4);mvc.perform(leader(post("/api/activities/{id}/close",f.activity()))).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("ENDED"));mvc.perform(leader(post("/api/activities/{id}/close",f.activity()))).andExpect(status().isOk());assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM t_credit_record WHERE activity_id=? AND kind='BASE' AND user_id=4 AND points=2",Long.class,f.activity()));assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM t_credit_record WHERE activity_id=?",Long.class,f.activity()));}
    @Test void earlyCloseAndRoleDenied()throws Exception{var f=fixture("OPEN",2);mvc.perform(leader(post("/api/activities/{id}/close",f.activity()))).andExpect(status().isConflict());mvc.perform(student(post("/api/activities/{id}/close",f.activity()))).andExpect(status().isForbidden());mvc.perform(otherLeader(get("/api/activities/{id}/checkin-summary",f.activity()))).andExpect(status().isForbidden());}
    @Test void checkOutsideWindow()throws Exception{var f=fixture("OPEN",2);seedReg(f.activity(),4);check(f,f.code()).andExpect(status().isConflict());}
}
