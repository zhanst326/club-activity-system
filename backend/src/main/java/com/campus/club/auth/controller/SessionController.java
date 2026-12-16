package com.campus.club.auth.controller;

import com.campus.club.auth.application.AuthService;
import com.campus.club.auth.dto.CsrfData;
import com.campus.club.auth.dto.LoginRequest;
import com.campus.club.auth.dto.SessionData;
import com.campus.club.common.response.ApiResponse;
import com.campus.club.security.ActorContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/session")
public class SessionController {
    private final AuthService auth;
    private final ActorContext actorContext;

    public SessionController(AuthService auth, ActorContext actorContext) {
        this.auth = auth;
        this.actorContext = actorContext;
    }

    @GetMapping("/csrf")
    public ApiResponse<CsrfData> csrf(@RequestAttribute("_csrf") CsrfToken token) {
        return ApiResponse.success(new CsrfData(token.getHeaderName(), token.getToken()));
    }

    @PostMapping
    public ApiResponse<SessionData> login(@Valid @RequestBody LoginRequest input,
                                         HttpServletRequest request, HttpServletResponse response) {
        return ApiResponse.success(auth.login(input, request, response));
    }

    @GetMapping
    public ApiResponse<SessionData> current() {
        return ApiResponse.success(SessionData.from(actorContext.current()));
    }
    // POST /api/session/logout is handled by Spring Security's LogoutFilter.
}
