package SkillSpike.security;

import SkillSpike.entity.User;

/** The authenticated principal, built from the JWT (no DB lookup needed per request). */
public record AuthUser(Long id, String username, User.Role role) {

    public boolean isAdmin() {
        return role == User.Role.ADMIN;
    }
}
