package com.campus.club.security;

import com.campus.club.common.constant.ErrorCode;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/** Fixed messages only: no user-supplied strings or internal details. */
public final class SecurityJson {
    private SecurityJson() { }

    public static void write(HttpServletResponse response, int status, ErrorCode code) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json");
        response.setHeader("Cache-Control", "no-store");
        response.getWriter().write("{\"code\":\"%s\",\"message\":\"%s\",\"data\":null}"
                .formatted(code.getCode(), code.getMessage()));
    }
}
