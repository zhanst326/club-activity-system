package com.campus.club.auth.dto;

import com.campus.club.auth.domain.UserRole;
import com.campus.club.security.Actor;

/** session=true is a status indicator, not the secret session ID. */
public record SessionData(boolean session, long userId, String account, String name, UserRole role) {
    public static SessionData from(Actor actor) {
        return new SessionData(true, actor.id(), actor.account(), actor.name(), actor.role());
    }
}
