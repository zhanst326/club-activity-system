package com.campus.club.auth.application;

import com.campus.club.auth.domain.User;
import com.campus.club.auth.domain.UserRole;
import com.campus.club.auth.dto.LoginRequest;
import com.campus.club.auth.dto.SessionData;
import com.campus.club.auth.repository.UserRepository;
import com.campus.club.common.constant.ErrorCode;
import com.campus.club.common.exception.BusinessException;
import com.campus.club.security.Actor;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Service;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/** C-15: verify pre-provisioned accounts and establish server-side session (IF-03). */
@Service
public class AuthService implements AuthenticationManager {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final SecurityContextRepository contexts;
    private final CsrfTokenRepository csrfTokens;
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder encoder,
                       SecurityContextRepository contexts, CsrfTokenRepository csrfTokens) {
        this.users = users;
        this.encoder = encoder;
        this.contexts = contexts;
        this.csrfTokens = csrfTokens;
        this.dummyHash = encoder.encode(UUID.randomUUID().toString());
    }

    @Override
    public Authentication authenticate(Authentication input) {
        if (!(input.getCredentials() instanceof String password)
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BadCredentialsException("Invalid credentials");
        }
        User user = users.findByAccount(input.getName().strip()).orElse(null);
        boolean validPassword = encoder.matches(password, user == null ? dummyHash : user.getCredentialHash());
        if (user == null || !validPassword || !Boolean.TRUE.equals(user.getEnabled())) {
            throw new BadCredentialsException("Invalid credentials");
        }
        UserRole role = UserRole.valueOf(user.getRole());
        Actor actor = new Actor(user.getId(), user.getStudentNo(), user.getName(), role);
        return UsernamePasswordAuthenticationToken.authenticated(actor, null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role.name())));
    }

    public SessionData login(LoginRequest input, HttpServletRequest request, HttpServletResponse response) {
        if (input.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new BusinessException(ErrorCode.E02, "密码的 UTF-8 长度不得超过72字节");
        }
        Authentication authenticated;
        try {
            authenticated = authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                    input.account(), input.password()));
        } catch (BadCredentialsException ex) {
            throw new BusinessException(ErrorCode.E01);
        }
        // If a session exists, rotate its ID to prevent session fixation.
        if (request.getSession(false) != null) request.changeSessionId();
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authenticated);
        SecurityContextHolder.setContext(context);
        contexts.saveContext(context, request, response);
        // The next unsafe frontend request obtains a fresh token.
        csrfTokens.saveToken(null, request, response);
        return SessionData.from((Actor) authenticated.getPrincipal());
    }
}
