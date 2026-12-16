package com.campus.club.activity;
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
class ActivityIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    @Autowired CheckCodeService codes;
    @MockitoBean SchoolYearService years;
    MockMvc mvc;
    record Fixture(long activity,long venue,long booking,String title,LocalDateTime start) {}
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
    private LocalDateTime future(){return LocalDateTime.now(ZoneId.of("Asia/Shanghai")).plusDays(5).withHour(10).withMinute(0).withSecond(0).withNano(0);}
    private long newVenue(){String n="S6_TEST_"+UUID.randomUUID();jdbc.update("INSERT INTO t_venue_venue(name,capacity,is_open) VALUES(?,50,1)",n);return jdbc.queryForObject("SELECT id FROM t_venue_venue WHERE name=?",Long.class,n);}
    private Fixture fixture(long venue,LocalDateTime start){
        String title="S6_TEST_"+UUID.randomUUID();var end=start.plusHours(1);
        jdbc.update("INSERT INTO t_activity_activity(club_id,title,type,description,reg_start,reg_end,start_at,end_at,check_start,check_end,capacity,points,status) VALUES(1,?,'科技','测试说明',?,?,?,?,?,?,20,2,'DRAFT')",title,start.minusDays(2),start.minusDays(1),start,end,start,end);
        long a=jdbc.queryForObject("SELECT id FROM t_activity_activity WHERE title=?",Long.class,title);
        jdbc.update("INSERT INTO t_venue_booking(activity_id,venue_id,start_at,end_at,status) VALUES(?,?,?,?,'PENDING')",a,venue,start,end);
        long b=jdbc.queryForObject("SELECT id FROM t_venue_booking WHERE activity_id=?",Long.class,a);return new Fixture(a,venue,b,title,start);
    }
    private Fixture fixture(){return fixture(newVenue(),future());}
    private String body(Fixture f){var s=f.start();return """
        {"title":"%s","type":"科技","description":"测试说明","regStart":"%s","regEnd":"%s","startAt":"%s","endAt":"%s","checkStart":"%s","checkEnd":"%s","capacity":20,"points":2,"bookingId":%d}
        """.formatted(f.title(),s.minusDays(2),s.minusDays(1),s,s.plusHours(1),s,s.plusHours(1),f.booking());}
    private void submit(Fixture f)throws Exception{mvc.perform(json(leader(post("/api/activities/{id}/submit",f.activity())),body(f))).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("PENDING"));}
    private MockHttpServletRequestBuilder decision(Fixture f,String input)throws Exception{return json(admin(post("/api/activities/{id}/decision",f.activity())),input);}
    private void publish(Fixture f)throws Exception{submit(f);mvc.perform(decision(f,"{\"decision\":\"APPROVED\"}")).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("PUBLISHED"));}
    private String state(String table,long id){return jdbc.queryForObject("SELECT status FROM "+table+" WHERE id=?",String.class,id);}
    @Test void submitPublishAndPublicDetail()throws Exception{
        Fixture f=fixture();mvc.perform(student(get("/api/activities/{id}",f.activity()))).andExpect(status().isNotFound());publish(f);
        assertEquals("CONFIRMED",state("t_venue_booking",f.booking()));
        mvc.perform(student(get("/api/activities/{id}",f.activity()))).andExpect(status().isOk()).andExpect(jsonPath("$.data.remaining").value(20)).andExpect(jsonPath("$.data.codeHash").doesNotExist()).andExpect(jsonPath("$.data.codeCipher").doesNotExist());
        mvc.perform(student(get("/api/activities/{id}/share-link",f.activity()))).andExpect(status().isOk()).andExpect(jsonPath("$.data.link").value("/activity/"+f.activity()));
        assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM t_message_message WHERE recipient_id=4 AND event_id=?",Long.class,"activity:"+f.activity()+":published"));
        assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM t_audit_log WHERE object_type='ACTIVITY' AND object_id=? AND action='ACTIVITY_DECISION'",Long.class,f.activity()));
        mvc.perform(decision(f,"{\"decision\":\"APPROVED\"}")).andExpect(status().isConflict());
    }
    @Test void rejectionRequiresReasonAndDoesNotPublish()throws Exception{
        Fixture f=fixture();submit(f);mvc.perform(decision(f,"{\"decision\":\"REJECTED\"}")).andExpect(status().isBadRequest());
        mvc.perform(decision(f,"{\"decision\":\"REJECTED\",\"opinion\":\"请修改材料\"}")).andExpect(status().isOk());
        assertEquals("REJECTED",state("t_activity_activity",f.activity()));assertEquals("REJECTED",state("t_venue_booking",f.booking()));mvc.perform(student(get("/api/activities/{id}",f.activity()))).andExpect(status().isNotFound());
        mvc.perform(json(leader(patch("/api/activities/{id}/draft",f.activity())),body(f))).andExpect(status().isOk());assertEquals("DRAFT",state("t_activity_activity",f.activity()));
    }
    @Test void overlapCannotConfirmSecondPendingBooking()throws Exception{
        long venue=newVenue();var s=future();Fixture f=fixture(venue,s),other=fixture(venue,s.plusMinutes(30));submit(f);submit(other);
        mvc.perform(decision(f,"{\"decision\":\"APPROVED\"}")).andExpect(status().isOk());mvc.perform(decision(other,"{\"decision\":\"APPROVED\"}")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("E06"));
        assertEquals("PENDING",state("t_activity_activity",other.activity()));assertEquals("PENDING",state("t_venue_booking",other.booking()));
    }
    @Test void cancellationReleasesBookingAndNotifiesParticipants()throws Exception{
        Fixture f=fixture();publish(f);jdbc.update("INSERT INTO t_signup_registration(activity_id,user_id,registered_at,status) VALUES(?,4,NOW(),'ACTIVE')",f.activity());
        mvc.perform(leader(post("/api/activities/{id}/cancel",f.activity()))).andExpect(status().isOk());assertEquals("CANCELLED",state("t_activity_activity",f.activity()));assertEquals("RELEASED",state("t_venue_booking",f.booking()));
        assertEquals("CANCELLED",jdbc.queryForObject("SELECT status FROM t_signup_registration WHERE activity_id=? AND user_id=4",String.class,f.activity()));
        assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM t_message_message WHERE recipient_id=4 AND event_id=?",Long.class,"activity:"+f.activity()+":cancelled"));mvc.perform(student(get("/api/activities/{id}",f.activity()))).andExpect(status().isNotFound());
    }
    @Test void roleOwnershipAndCodeDigest()throws Exception{
        Fixture f=fixture();mvc.perform(json(otherLeader(post("/api/activities/{id}/submit",f.activity())),body(f))).andExpect(status().isForbidden());publish(f);
        mvc.perform(student(get("/api/activities/{id}/check-code",f.activity()))).andExpect(status().isForbidden());mvc.perform(otherLeader(get("/api/activities/{id}/check-code",f.activity()))).andExpect(status().isForbidden());
        var response=mvc.perform(leader(get("/api/activities/{id}/check-code",f.activity()))).andExpect(status().isOk()).andReturn();String code=JsonPath.read(response.getResponse().getContentAsString(),"$.data.code");assertTrue(code.matches("[0-9]{8}"));String hash=jdbc.queryForObject("SELECT code_hash FROM t_activity_activity WHERE id=?",String.class,f.activity());String cipher=jdbc.queryForObject("SELECT code_cipher FROM t_activity_activity WHERE id=?",String.class,f.activity());assertTrue(codes.matches(code,hash));assertNotEquals(code,cipher);assertNotEquals(code,hash);
    }
    @Test void messagesArePrivateAndReadIsIdempotent()throws Exception{
        Fixture f=fixture();publish(f);long message=jdbc.queryForObject("SELECT id FROM t_message_message WHERE recipient_id=4 AND event_id=?",Long.class,"activity:"+f.activity()+":published");
        mvc.perform(otherLeader(patch("/api/messages/{id}/read",message))).andExpect(status().isNotFound());mvc.perform(student(patch("/api/messages/{id}/read",message))).andExpect(status().isOk());mvc.perform(student(patch("/api/messages/{id}/read",message))).andExpect(status().isOk());
        assertEquals(1,jdbc.queryForObject("SELECT is_read FROM t_message_message WHERE id=?",Integer.class,message));mvc.perform(student(get("/api/messages"))).andExpect(status().isOk());
    }
    @Test void invalidScheduleAndMissingCsrf()throws Exception{
        Fixture f=fixture();mvc.perform(json(leader(post("/api/activities/{id}/submit",f.activity())),body(f).replace("\"capacity\":20","\"capacity\":0"))).andExpect(status().isBadRequest());
        mvc.perform(post("/api/activities/{id}/submit",f.activity()).contentType(MediaType.APPLICATION_JSON).content(body(f))).andExpect(status().isForbidden());
        mvc.perform(get("/api/activities")).andExpect(status().isUnauthorized());
    }
    @Test void publicFiltersHideDrafts()throws Exception{
        Fixture f=fixture();publish(f);Fixture hidden=fixture();var r=mvc.perform(student(get("/api/activities").param("type","科技").param("date",f.start().toLocalDate().toString()).param("clubId","1").param("size","100"))).andExpect(status().isOk()).andReturn();List<Number> ids=JsonPath.read(r.getResponse().getContentAsString(),"$.data.items[*].id");assertTrue(ids.stream().anyMatch(x->x.longValue()==f.activity()));assertFalse(ids.stream().anyMatch(x->x.longValue()==hidden.activity()));
    }
    @Test void approvalAfterRegistrationStartsIsRejected()throws Exception{
        Fixture f=fixture();submit(f);
        jdbc.update("UPDATE t_activity_activity SET reg_start=? WHERE id=?",LocalDateTime.now(ZoneId.of("Asia/Shanghai")).minusHours(1).withNano(0),f.activity());
        mvc.perform(decision(f,"{\"decision\":\"APPROVED\"}")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("E05"));
        assertEquals("PENDING",state("t_activity_activity",f.activity()));assertEquals("PENDING",state("t_venue_booking",f.booking()));
    }
    @Test void editingActivityTimesReleasesOldPendingBooking()throws Exception{
        Fixture f=fixture();Fixture changed=new Fixture(f.activity(),f.venue(),f.booking(),f.title(),f.start().plusDays(1));
        mvc.perform(json(leader(patch("/api/activities/{id}/draft",f.activity())),body(changed))).andExpect(status().isOk()).andExpect(jsonPath("$.data.bookingStatus").value("RELEASED"));
        assertEquals("RELEASED",state("t_venue_booking",f.booking()));assertEquals("DRAFT",state("t_activity_activity",f.activity()));
        mvc.perform(json(leader(post("/api/activities/{id}/submit",f.activity())),body(changed))).andExpect(status().isConflict());
    }
}
