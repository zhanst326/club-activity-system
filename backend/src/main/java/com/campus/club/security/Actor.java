package com.campus.club.security;

import com.campus.club.auth.domain.UserRole;
import java.io.Serializable;
import java.security.Principal;

/** Session principal contains only identity and role, never a password or hash. */
public record Actor(long id, String account, String name, UserRole role)
        implements Principal, Serializable {
    @Override
    public String getName() { return account; }
}
