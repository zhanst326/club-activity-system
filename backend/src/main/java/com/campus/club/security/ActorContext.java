package com.campus.club.security;

import com.campus.club.auth.domain.UserRole;
import com.campus.club.common.constant.ErrorCode;
import com.campus.club.common.exception.BusinessException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** IF-31 helpers. Object ownership must be loaded from the database, never trusted from the client. */
@Component
public class ActorContext {
    public Actor current() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof Actor actor)) {
            throw new BusinessException(ErrorCode.E03);
        }
        return actor;
    }

    public Actor requireRole(UserRole... allowed) {
        Actor actor = current();
        for (UserRole role : allowed) {
            if (actor.role() == role) return actor;
        }
        throw new BusinessException(ErrorCode.E03);
    }

    public Actor requireSelf(long ownerId) {
        Actor actor = current();
        if (actor.id() != ownerId) throw new BusinessException(ErrorCode.E03);
        return actor;
    }

    public Actor requireClubLeader(long leaderIdFromDatabase) {
        Actor actor = requireRole(UserRole.LEADER);
        if (actor.id() != leaderIdFromDatabase) throw new BusinessException(ErrorCode.E03);
        return actor;
    }
}
