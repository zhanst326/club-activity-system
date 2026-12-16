package com.campus.club.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @Size(max = 32) String account,
        @NotBlank @Size(max = 72) String password
) {
    @Override
    public String toString() { return "LoginRequest[redacted]"; }
}
