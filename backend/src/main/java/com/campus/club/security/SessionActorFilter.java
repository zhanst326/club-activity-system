package com.campus.club.security;

import com.campus.club.auth.repository.UserRepository;
import com.campus.club.common.constant.ErrorCode;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

/** Revalidate an existing session's account status and role before authorization. */
public class SessionActorFilter extends OncePerRequestFilter {
    private static final Logger log = LoggerFactory.getLogger(SessionActorFilter.class);
    private final UserRepository users;

    public SessionActorFilter(UserRepository users) { this.users = users; }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Actor actor) {
            boolean valid;
            try {
                valid = users.findById(actor.id())
                        .filter(u -> Boolean.TRUE.equals(u.getEnabled()))
                        .filter(u -> actor.role().name().equals(u.getRole()))
                        .filter(u -> actor.account().equals(u.getStudentNo()))
                        .isPresent();
            } catch (RuntimeException ex) {
                log.error("Session verification failed: {}", ex.getClass().getName());
                SecurityJson.write(response, 500, ErrorCode.E08);
                return;
            }
            if (!valid) {
                SecurityContextHolder.clearContext();
                HttpSession session = request.getSession(false);
                if (session != null) session.invalidate();
                SecurityJson.write(response, 401, ErrorCode.E03);
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
