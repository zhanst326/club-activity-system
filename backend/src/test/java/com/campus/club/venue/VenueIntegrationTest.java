package com.campus.club.venue;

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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import java.util.List;
import java.util.UUID;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.security.core.context.SecurityContextHolder;
import com.campus.club.common.exception.BusinessException;
import com.campus.club.common.constant.ErrorCode;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Local integration tests; all fixture mutations are rolled back. */
@SpringBootTest
@Transactional
class VenueIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.campus.club.venue.application.VenueService service;
    @MockitoBean SchoolYearService years;
    private MockMvc mvc;
    @BeforeEach void setup() {
        mvc=MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        when(years.currentYear()).thenReturn("2026-2027");
    }
    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request,long id,String account,UserRole role) throws Exception {
        var actor=new Actor(id,account,"模拟测试",role);
        var auth=UsernamePasswordAuthenticationToken.authenticated(actor,null,List.of(new SimpleGrantedAuthority("ROLE_"+role.name())));
        MvcResult bootstrap=mvc.perform(get("/api/session/csrf")).andExpect(status().isOk()).andReturn();
        Cookie cookie=bootstrap.getResponse().getCookie("XSRF-TOKEN");
        assertNotNull(cookie);
        String token=JsonPath.read(bootstrap.getResponse().getContentAsString(),"$.data.token");
        return request.with(authentication(auth)).cookie(cookie).header("X-XSRF-TOKEN",token);
    }
    private MockHttpServletRequestBuilder leader(MockHttpServletRequestBuilder r) throws Exception { return as(r,2,"LEADER001",UserRole.LEADER); }
    private MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder r) throws Exception { return as(r,1,"ADMIN001",UserRole.ADMIN); }
    private MockHttpServletRequestBuilder student(MockHttpServletRequestBuilder r) throws Exception { return as(r,4,"STUDENT001",UserRole.STUDENT); }

    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder r,String body){return r.contentType(MediaType.APPLICATION_JSON).content(body);}
    private long id(MvcResult r,String field) throws Exception {Number n=JsonPath.read(r.getResponse().getContentAsString(),"$.data."+field);return n.longValue();}
    private long venue(int capacity,boolean open) throws Exception {
        return id(mvc.perform(json(admin(post("/api/venues")),"{\"name\":\"S5_TEST_%s\",\"capacity\":%d,\"isOpen\":%s}".formatted(UUID.randomUUID(),capacity,open)))
            .andExpect(status().isOk()).andReturn(),"id");
    }
    private LocalDateTime start(){return LocalDateTime.now(ZoneId.of("Asia/Shanghai")).plusDays(5).withHour(10).withMinute(0).withSecond(0).withNano(0);}
    private void validClub(){jdbc.update("UPDATE t_club_club SET status='ACTIVE',valid_year='2026-2027' WHERE id=1");}
    private String draft(long venue,LocalDateTime start,int capacity){
        LocalDateTime end=start.plusHours(1);
        return """
            {"venueId":%d,"startAt":"%s","endAt":"%s","draft":{"clubId":1,"title":"S5测试","type":"科技","regStart":"%s","regEnd":"%s","startAt":"%s","endAt":"%s","checkStart":"%s","checkEnd":"%s","capacity":%d,"points":2,"description":"测试草稿"}}
            """.formatted(venue,start,end,start.minusDays(2),start.minusDays(1),start,end,start,end,capacity);
    }
    private MvcResult book(long venue,LocalDateTime start,int capacity) throws Exception {
        return mvc.perform(json(leader(post("/api/bookings")),draft(venue,start,capacity))).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("PENDING")).andReturn();
    }
    private MockHttpServletRequestBuilder availability(long venue,LocalDateTime start,LocalDateTime end,int capacity) throws Exception {
        return leader(get("/api/venues/{id}/availability",venue).param("startAt",start.toString()).param("endAt",end.toString()).param("capacity",String.valueOf(capacity)));
    }
    private void authenticateAdmin(){var actor=new Actor(1,"ADMIN001","管理员",UserRole.ADMIN);var auth=UsernamePasswordAuthenticationToken.authenticated(actor,null,List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));SecurityContextHolder.getContext().setAuthentication(auth);}
    private void confirm(long activity){jdbc.update("UPDATE t_activity_activity SET status='PENDING' WHERE id=?",activity);authenticateAdmin();try{service.confirmForActivity(activity);jdbc.update("UPDATE t_activity_activity SET status='PUBLISHED' WHERE id=?",activity);}finally{SecurityContextHolder.clearContext();}}
    @Test void adminMaintainsVenueAndLeaderReads() throws Exception {
        long v=venue(30,true);
        mvc.perform(json(admin(patch("/api/venues/{id}",v)),"{\"capacity\":40,\"isOpen\":false}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.data.capacity").value(40)).andExpect(jsonPath("$.data.isOpen").value(false));
        mvc.perform(leader(get("/api/venues"))).andExpect(status().isOk());
        mvc.perform(json(leader(patch("/api/venues/{id}",v)),"{\"capacity\":50}")).andExpect(status().isForbidden());
    }
    @Test void closedAndInsufficientVenuesRejectBooking() throws Exception {
        validClub();long closed=venue(30,false),small=venue(5,true);var s=start();
        mvc.perform(availability(closed,s,s.plusHours(1),10)).andExpect(jsonPath("$.data.available").value(false));
        mvc.perform(json(leader(post("/api/bookings")),draft(closed,s,10))).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("E06"));
        mvc.perform(json(leader(post("/api/bookings")),draft(small,s,10))).andExpect(status().isConflict());
    }
    @Test void pendingDoesNotOccupyAndConfirmationRejectsOverlap() throws Exception {
        validClub();long v=venue(50,true);var s=start();long a=id(book(v,s,20),"activityId"),b=id(book(v,s.plusMinutes(30),20),"activityId");
        mvc.perform(availability(v,s,s.plusHours(1),20)).andExpect(jsonPath("$.data.available").value(true));
        confirm(a);mvc.perform(availability(v,s.plusMinutes(30),s.plusHours(2),20)).andExpect(jsonPath("$.data.available").value(false));
        jdbc.update("UPDATE t_activity_activity SET status='PENDING' WHERE id=?",b);authenticateAdmin();
        try{var ex=assertThrows(BusinessException.class,()->service.confirmForActivity(b));assertEquals(ErrorCode.E06,ex.getErrorCode());}finally{SecurityContextHolder.clearContext();}
        assertEquals("PENDING",jdbc.queryForObject("SELECT status FROM t_venue_booking WHERE activity_id=?",String.class,b));
    }
    @Test void adjacentIntervalsAreAllowed() throws Exception {
        validClub();long v=venue(50,true);var s=start();confirm(id(book(v,s,20),"activityId"));
        mvc.perform(availability(v,s.plusHours(1),s.plusHours(2),20)).andExpect(status().isOk()).andExpect(jsonPath("$.data.available").value(true));
        book(v,s.plusHours(1),20);
    }
    @Test void cannotReduceCapacityBelowConfirmedOrDeleteBookingByClosing() throws Exception {
        validClub();long v=venue(50,true);var s=start();long a=id(book(v,s,30),"activityId");confirm(a);
        mvc.perform(json(admin(patch("/api/venues/{id}",v)),"{\"capacity\":29}")).andExpect(status().isConflict());
        mvc.perform(json(admin(patch("/api/venues/{id}",v)),"{\"isOpen\":false}")).andExpect(status().isOk());
        assertEquals("CONFIRMED",jdbc.queryForObject("SELECT status FROM t_venue_booking WHERE activity_id=?",String.class,a));
    }
    @Test void existingDraftCanReplaceOnlyOwnPendingBooking() throws Exception {
        validClub();long v=venue(50,true),w=venue(50,true);var s=start();var first=book(v,s,20);long a=id(first,"activityId"),b=id(first,"bookingId");
        String body="{\"activityId\":%d,\"venueId\":%d,\"startAt\":\"%s\",\"endAt\":\"%s\"}".formatted(a,w,s,s.plusHours(1));
        mvc.perform(json(as(post("/api/bookings"),3,"LEADER002",UserRole.LEADER),body)).andExpect(status().isForbidden());
        mvc.perform(json(leader(post("/api/bookings")),body)).andExpect(status().isOk());
        assertEquals("RELEASED",jdbc.queryForObject("SELECT status FROM t_venue_booking WHERE id=?",String.class,b));
        assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM t_venue_booking WHERE activity_id=? AND status='PENDING'",Long.class,a));
    }
    @Test void invalidIntervalAndUnauthorizedRequestsRejected() throws Exception {
        long v=venue(50,true);var s=start();mvc.perform(availability(v,s,s,20)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/venues")).andExpect(status().isUnauthorized());
        mvc.perform(student(get("/api/venues"))).andExpect(status().isForbidden());
        mvc.perform(json(student(post("/api/bookings")),draft(v,s,20))).andExpect(status().isForbidden());
    }
    @Test void closingBeforeConfirmationRejectsWithoutChangingPending() throws Exception {
        validClub();long v=venue(50,true);long a=id(book(v,start(),20),"activityId");
        mvc.perform(json(admin(patch("/api/venues/{id}",v)),"{\"isOpen\":false}")).andExpect(status().isOk());
        jdbc.update("UPDATE t_activity_activity SET status='PENDING' WHERE id=?",a);authenticateAdmin();
        try{assertEquals(ErrorCode.E06,assertThrows(BusinessException.class,()->service.confirmForActivity(a)).getErrorCode());}finally{SecurityContextHolder.clearContext();}
        assertEquals("PENDING",jdbc.queryForObject("SELECT status FROM t_venue_booking WHERE activity_id=?",String.class,a));
    }
}
