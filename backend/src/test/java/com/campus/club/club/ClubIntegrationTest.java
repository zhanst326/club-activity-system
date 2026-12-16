package com.campus.club.club;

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
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Local integration tests; all fixture mutations are rolled back. */
@SpringBootTest
@Transactional
class ClubIntegrationTest {
    @Autowired WebApplicationContext context;
    @Autowired JdbcTemplate jdbc;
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
    private String payload(String name) { return "{\"name\":\"%s\",\"category\":\"科技\",\"intro\":\"测试简介\",\"contact\":\"测试联系\"}".formatted(name); }
    private String newName() { return "S4_TEST_"+UUID.randomUUID(); }
    private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder r,String body) { return r.contentType(MediaType.APPLICATION_JSON).content(body); }
    private MvcResult register(String name) throws Exception { return mvc.perform(json(leader(post("/api/clubs")),payload(name))).andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("PENDING")).andReturn(); }
    private long id(MvcResult r,String field) throws Exception { Number n=JsonPath.read(r.getResponse().getContentAsString(),"$.data."+field); return n.longValue(); }
    private void decide(String path,long review,String status,String opinion) throws Exception {
        mvc.perform(json(admin(post(path,review)),"{\"decision\":\"%s\",\"opinion\":\"%s\"}".formatted(status,opinion))).andExpect(status().isOk());
    }
    @Test void registrationApprovalSearchAndAudit() throws Exception {
        String name=newName(); var r=register(name); long club=id(r,"clubId"), review=id(r,"reviewId");
        mvc.perform(student(get("/api/clubs/{id}",club))).andExpect(status().isNotFound());
        decide("/api/club-reviews/{id}/decision",review,"APPROVED","通过");
        mvc.perform(student(get("/api/clubs").param("keyword",name))).andExpect(status().isOk()).andExpect(jsonPath("$.data.total").value(1)).andExpect(jsonPath("$.data.items[0].name").value(name));
        assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM t_message_message WHERE object_type='CLUB' AND object_id=? AND recipient_id=2",Long.class,club));
        assertEquals(1L,jdbc.queryForObject("SELECT COUNT(*) FROM t_audit_log WHERE object_type='CLUB' AND object_id=? AND operator_id=1",Long.class,club));
        mvc.perform(json(admin(post("/api/club-reviews/{id}/decision",review)),"{\"decision\":\"APPROVED\"}")).andExpect(status().isConflict());
    }
    @Test void rejectsDuplicateNameAndMissingFields() throws Exception {
        String name=newName(); register(name);
        mvc.perform(json(leader(post("/api/clubs")),payload(name))).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("E02"));
        mvc.perform(json(leader(post("/api/clubs")),"{}")).andExpect(status().isBadRequest());
    }
    @Test void ownerCanEditButOtherLeaderCannot() throws Exception {
        jdbc.update("UPDATE t_club_club SET status='ACTIVE',valid_year='2026-2027' WHERE id=1");
        String update="{\"intro\":\"新简介\",\"contact\":\"\"}";
        mvc.perform(json(leader(patch("/api/clubs/1")),update)).andExpect(status().isOk()).andExpect(jsonPath("$.data.intro").value("新简介"));
        mvc.perform(json(as(patch("/api/clubs/1"),3,"LEADER002",UserRole.LEADER),update)).andExpect(status().isForbidden());
        mvc.perform(student(get("/api/clubs/1"))).andExpect(status().isOk()).andExpect(jsonPath("$.data.intro").value("新简介"));
    }
    @Test void rejectionRequiresReasonAndOriginalOwnerMayResubmit() throws Exception {
        String name=newName(); var r=register(name); long review=id(r,"reviewId"), club=id(r,"clubId");
        mvc.perform(json(admin(post("/api/club-reviews/{id}/decision",review)),"{\"decision\":\"REJECTED\"}")).andExpect(status().isBadRequest());
        decide("/api/club-reviews/{id}/decision",review,"REJECTED","资料不全");
        var again=register(name); assertEquals(club,id(again,"clubId")); assertNotEquals(review,id(again,"reviewId"));
    }
    @Test void annualApprovalRefreshesValidityAndRejectsDuplicate() throws Exception {
        jdbc.update("UPDATE t_club_club SET valid_year='2025-2026' WHERE id=1");
        String body="{\"schoolYear\":\"2026-2027\",\"materials\":\"年度活动总结\"}";
        mvc.perform(student(get("/api/clubs/1"))).andExpect(status().isNotFound());
        var r=mvc.perform(json(leader(post("/api/clubs/1/annual-reviews")),body)).andExpect(status().isOk()).andReturn();
        mvc.perform(json(leader(post("/api/clubs/1/annual-reviews")),body)).andExpect(status().isConflict());
        decide("/api/annual-reviews/{id}/decision",id(r,"reviewId"),"APPROVED","通过");
        mvc.perform(student(get("/api/clubs/1"))).andExpect(status().isOk()).andExpect(jsonPath("$.data.validYear").value("2026-2027"));
    }
    @Test void annualRejectionKeepsOldYear() throws Exception {
        jdbc.update("UPDATE t_club_club SET valid_year='2025-2026' WHERE id=1");
        var r=mvc.perform(json(leader(post("/api/clubs/1/annual-reviews")),"{\"schoolYear\":\"2026-2027\",\"materials\":\"材料\"}")).andExpect(status().isOk()).andReturn();
        decide("/api/annual-reviews/{id}/decision",id(r,"reviewId"),"REJECTED","补充材料");
        assertEquals("2025-2026",jdbc.queryForObject("SELECT valid_year FROM t_club_club WHERE id=1",String.class));
    }
    @Test void authorizationAndCsrf() throws Exception {
        mvc.perform(get("/api/clubs")).andExpect(status().isUnauthorized());
        mvc.perform(json(student(post("/api/clubs")),payload(newName()))).andExpect(status().isForbidden());
        mvc.perform(student(get("/api/club-reviews"))).andExpect(status().isForbidden());
        mvc.perform(student(get("/api/clubs/mine"))).andExpect(status().isForbidden());
        mvc.perform(post("/api/clubs")).andExpect(status().isForbidden());
    }
    @Test void adminAndLeaderReviewListsAreScoped() throws Exception {
        register(newName());
        mvc.perform(leader(get("/api/club-reviews/mine"))).andExpect(status().isOk()).andExpect(jsonPath("$.data.items").isArray());
        mvc.perform(admin(get("/api/club-reviews").param("status","PENDING"))).andExpect(status().isOk()).andExpect(jsonPath("$.data.items").isArray());
        mvc.perform(leader(get("/api/club-reviews"))).andExpect(status().isForbidden());
    }
}
