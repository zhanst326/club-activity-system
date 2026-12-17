package com.campus.club.auth;

import com.campus.club.auth.domain.UserRole;
import com.campus.club.common.exception.BusinessException;
import com.campus.club.security.Actor;
import com.campus.club.security.ActorContext;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import com.jayway.jsonpath.JsonPath;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Integration tests against the local S1 fixture database, without modifying its records. */
@SpringBootTest
class SessionIntegrationTest {
    @Autowired private WebApplicationContext context;
    private MockMvc mvc;
    private static final String DEMO_PASSWORD = "ClubDemo!2026";

    @BeforeEach
    void setup() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private String body(String account, String password) {
        return "{\"account\":\"%s\",\"password\":\"%s\"}".formatted(account, password);
    }

    /** Use the real token endpoint and cookie, rather than bypassing CSRF in tests. */
    private MockHttpServletRequestBuilder withCsrf(MockHttpServletRequestBuilder request,
                                                    MockHttpSession session) throws Exception {
        var bootstrap = get("/api/session/csrf");
        if (session != null) bootstrap.session(session);
        MvcResult result = mvc.perform(bootstrap).andExpect(status().isOk()).andReturn();
        Cookie cookie = result.getResponse().getCookie("XSRF-TOKEN");
        assertNotNull(cookie);
        String token = JsonPath.read(result.getResponse().getContentAsString(), "$.data.token");
        request.cookie(cookie).header("X-XSRF-TOKEN", token);
        if (session != null) request.session(session);
        return request;
    }

    private MockHttpSession login(String account, String role) throws Exception {
        MvcResult result = mvc.perform(withCsrf(post("/api/session"), null)
                        .contentType(MediaType.APPLICATION_JSON).content(body(account, DEMO_PASSWORD)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.role").value(role))
                .andExpect(jsonPath("$.data.session").value(true))
                .andExpect(jsonPath("$.data.credentialHash").doesNotExist())
                .andReturn();
        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertNotNull(session);
        assertNotNull(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY));
        return session;
    }

    @Test
    void threeRolesAndSessionPersistence() throws Exception {
        for (String[] row : new String[][] {{"STUDENT001", "STUDENT"}, {"LEADER001", "LEADER"}, {"ADMIN001", "ADMIN"}}) {
            MockHttpSession session = login(row[0], row[1]);
            mvc.perform(get("/api/session").session(session))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.data.role").value(row[1]))
                    .andExpect(jsonPath("$.data.account").value(row[0]));
        }
    }

    @Test
    void wrongPasswordDoesNotEstablishSession() throws Exception {
        MvcResult result = mvc.perform(withCsrf(post("/api/session"), null)
                        .contentType(MediaType.APPLICATION_JSON).content(body("STUDENT001", "wrong-password")))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("E01"))
                .andReturn();
        assertNull(result.getRequest().getSession(false));
    }

    @Test
    void unknownAccountAlsoReturnsE01() throws Exception {
        mvc.perform(withCsrf(post("/api/session"), null).contentType(MediaType.APPLICATION_JSON)
                        .content(body("UNKNOWN_ACCOUNT", DEMO_PASSWORD)))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("E01"));
    }

    @Test
    void anonymousSessionReadDenied() throws Exception {
        mvc.perform(get("/api/session")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("E03"));
    }

    @Test
    void csrfRequiredOnLogin() throws Exception {
        mvc.perform(post("/api/session").contentType(MediaType.APPLICATION_JSON)
                        .content(body("STUDENT001", DEMO_PASSWORD)))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("E03"));
    }

    @Test
    void csrfBootstrapDoesNotCreateSession() throws Exception {
        MvcResult result = mvc.perform(get("/api/session/csrf"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.token").isString())
                .andExpect(jsonPath("$.data.headerName").value("X-XSRF-TOKEN")).andReturn();
        assertNull(result.getRequest().getSession(false));
        Cookie cookie = result.getResponse().getCookie("XSRF-TOKEN");
        assertNotNull(cookie);
        assertTrue(cookie.isHttpOnly());
    }

    @Test
    void validationErrorReturnsE02() throws Exception {
        mvc.perform(withCsrf(post("/api/session"), null).contentType(MediaType.APPLICATION_JSON)
                        .content(body("", DEMO_PASSWORD)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("E02"));
    }

    @Test
    void adminRouteRejectsStudentAndLeader() throws Exception {
        for (String[] row : new String[][] {{"STUDENT001", "STUDENT"}, {"LEADER001", "LEADER"}}) {
            mvc.perform(get("/api/health/database").session(login(row[0], row[1])))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("E03"));
        }
        mvc.perform(get("/api/health/database").session(login("ADMIN001", "ADMIN")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.database").value(
                        System.getenv().getOrDefault(
                                "S11_EXPECTED_DATABASE",
                                "club_activity"
                        )
                ));
    }

    @Test
    void logoutInvalidatesSession() throws Exception {
        MockHttpSession session = login("STUDENT001", "STUDENT");
        mvc.perform(withCsrf(post("/api/session/logout"), session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value("OK"));
        assertTrue(session.isInvalid());
        mvc.perform(get("/api/session")).andExpect(status().isUnauthorized());
    }

    @Test
    void existingSessionIdRotatesOnLogin() throws Exception {
        MockHttpSession previous = new MockHttpSession();
        String oldId = previous.getId();
        MvcResult result = mvc.perform(withCsrf(post("/api/session"), previous)
                        .contentType(MediaType.APPLICATION_JSON).content(body("LEADER001", DEMO_PASSWORD)))
                .andExpect(status().isOk()).andReturn();
        assertNotEquals(oldId, result.getRequest().getSession(false).getId());
    }

    @Test
    void actorRoleAndOwnershipChecks() {
        ActorContext actorContext = new ActorContext();
        Actor actor = new Actor(2L, "LEADER001", "模拟负责人甲", UserRole.LEADER);
        Authentication auth = org.springframework.security.authentication.UsernamePasswordAuthenticationToken
                .authenticated(actor, null, java.util.List.of());
        var sc = SecurityContextHolder.createEmptyContext();
        sc.setAuthentication(auth);
        SecurityContextHolder.setContext(sc);
        try {
            assertEquals(actor, actorContext.requireClubLeader(2L));
            assertThrows(BusinessException.class, () -> actorContext.requireClubLeader(3L));
            assertThrows(BusinessException.class, () -> actorContext.requireRole(UserRole.ADMIN));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
