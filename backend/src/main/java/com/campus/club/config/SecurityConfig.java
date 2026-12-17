package com.campus.club.config;

import com.campus.club.auth.repository.UserRepository;
import com.campus.club.common.constant.ErrorCode;
import com.campus.club.security.SecurityJson;
import com.campus.club.security.SessionActorFilter;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;

@Configuration
public class SecurityConfig {
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    public CsrfTokenRepository csrfTokenRepository() {
        CookieCsrfTokenRepository repository = new CookieCsrfTokenRepository();
        repository.setCookieCustomizer(cookie -> cookie.httpOnly(true).sameSite("Lax"));
        return repository;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   SecurityContextRepository contexts,
                                                   CsrfTokenRepository csrfTokens,
                                                   UserRepository users) throws Exception {
        http
                .securityContext(c -> c.securityContextRepository(contexts).requireExplicitSave(true))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                .requestCache(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .csrf(c -> c.csrfTokenRepository(csrfTokens))
                .addFilterAfter(new SessionActorFilter(users), SecurityContextHolderFilter.class)
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, ex) -> SecurityJson.write(res, 401, ErrorCode.E03))
                        .accessDeniedHandler((req, res, ex) -> SecurityJson.write(res, 403, ErrorCode.E03)))
                .authorizeHttpRequests(a -> a
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        // S12: public SPA shell/static assets only; API authorization unchanged.
                        .requestMatchers(HttpMethod.GET, "/", "/index.html", "/favicon.ico", "/assets/**", "/login",
                                "/activities", "/leader", "/admin", "/clubs", "/venues",
                                "/activity-list", "/activity/{id}", "/manage-activities", "/activity-approvals", "/messages",
                                "/participation/{id}", "/my-registrations", "/manage-participation/{id}", "/my-quotas", "/quota-approvals",
                                "/my-credits", "/credit-corrections", "/reviews", "/reports").permitAll()
                        .requestMatchers(HttpMethod.HEAD, "/", "/index.html", "/favicon.ico", "/assets/**", "/login",
                                "/activities", "/leader", "/admin", "/clubs", "/venues",
                                "/activity-list", "/activity/{id}", "/manage-activities", "/activity-approvals", "/messages",
                                "/participation/{id}", "/my-registrations", "/manage-participation/{id}", "/my-quotas", "/quota-approvals",
                                "/my-credits", "/credit-corrections", "/reviews", "/reports").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/session/csrf").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/session").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/session", "/api/health").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/health/database").hasRole("ADMIN")
                        // MOD-02: exact routes; specific paths before public club detail.
                        .requestMatchers(HttpMethod.GET, "/api/clubs/mine", "/api/club-reviews/mine").hasRole("LEADER")
                        .requestMatchers(HttpMethod.GET, "/api/club-reviews").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/clubs", "/api/clubs/{id}", "/api/clubs/school-year").authenticated()
                        .requestMatchers(HttpMethod.POST, "/api/clubs", "/api/clubs/{id}/annual-reviews").hasRole("LEADER")
                        .requestMatchers(HttpMethod.PATCH, "/api/clubs/{id}").hasRole("LEADER")
                        .requestMatchers(HttpMethod.POST, "/api/club-reviews/{id}/decision", "/api/annual-reviews/{id}/decision").hasRole("ADMIN")
                        // MOD-05
                        .requestMatchers(HttpMethod.GET, "/api/venues", "/api/venues/{id}/availability").hasAnyRole("LEADER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/venues").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/venues/{id}").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/bookings/mine", "/api/activities/drafts").hasRole("LEADER")
                        .requestMatchers(HttpMethod.POST, "/api/bookings").hasRole("LEADER")
                        // MOD-03 (specific routes before activity detail).
                        .requestMatchers(HttpMethod.GET, "/api/activities/mine", "/api/activities/{id}/check-code").hasRole("LEADER")
                        .requestMatchers(HttpMethod.GET, "/api/activities/admin").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/activities/{id}/draft").hasRole("LEADER")
                        .requestMatchers(HttpMethod.POST, "/api/activities/{id}/submit", "/api/activities/{id}/cancel").hasRole("LEADER")
                        .requestMatchers(HttpMethod.POST, "/api/activities/{id}/decision").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/activities", "/api/activities/{id}", "/api/activities/{id}/share-link", "/api/messages").authenticated()
                        .requestMatchers(HttpMethod.PATCH, "/api/messages/{id}/read").authenticated()
                        // MOD-04: student registration/check-in, leader roster/closure, administrator quota approval.
                        .requestMatchers(HttpMethod.GET, "/api/activities/{id}/participation", "/api/registrations/mine").hasRole("STUDENT")
                        .requestMatchers(HttpMethod.POST, "/api/activities/{id}/registrations", "/api/registrations/{id}/cancel", "/api/activities/{id}/checkins").hasRole("STUDENT")
                        .requestMatchers(HttpMethod.GET, "/api/activities/{id}/registrations", "/api/activities/{id}/registrations/export", "/api/activities/{id}/checkin-summary", "/api/quota-requests/mine").hasRole("LEADER")
                        .requestMatchers(HttpMethod.POST, "/api/activities/{id}/quota-requests", "/api/activities/{id}/close").hasRole("LEADER")
                        .requestMatchers(HttpMethod.GET, "/api/quota-requests").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/quota-requests/{id}/decision").hasRole("ADMIN")
                        // MOD-06: student self-only credits and administrator corrections.
                        .requestMatchers(HttpMethod.GET, "/api/me/credits", "/api/me/credits/semesters").hasRole("STUDENT")
                        .requestMatchers(HttpMethod.GET, "/api/credits/anomalies").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/credits/corrections").hasRole("ADMIN")
                        // MOD-07: voluntary feedback, scoped aggregate and moderation.
                        .requestMatchers(HttpMethod.GET, "/api/review-activities").hasAnyRole("STUDENT", "LEADER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/activities/{id}/reviews/mine").hasRole("STUDENT")
                        .requestMatchers(HttpMethod.POST, "/api/activities/{id}/reviews").hasRole("STUDENT")
                        .requestMatchers(HttpMethod.GET, "/api/activities/{id}/reviews").hasAnyRole("LEADER", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/reviews/{id}/visibility").hasRole("ADMIN")
                        // MOD-08: report and export share the same authorization scope.
                        .requestMatchers(HttpMethod.GET, "/api/reports", "/api/reports/options", "/api/reports/export").hasAnyRole("LEADER", "ADMIN")
                        // New business routes must be explicitly authorized.
                        .anyRequest().denyAll())
                .logout(l -> l.logoutUrl("/api/session/logout")
                        .invalidateHttpSession(true)
                        .clearAuthentication(true)
                        .deleteCookies("JSESSIONID")
                        .logoutSuccessHandler((req, res, auth) -> SecurityJson.write(res, 200, ErrorCode.OK)));
        return http.build();
    }
}
