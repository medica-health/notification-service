package com.cdac.notification.security;

import org.springframework.security.oauth2.jwt.Jwt;

import java.util.UUID;

/**
 * The signed-in user, read from the verified access token. Controllers take
 * {@code @AuthenticationPrincipal Jwt jwt} and call {@link #from(Jwt)}.
 *
 * <p>Name and email come from the token, so they can be up to one token lifetime stale. Ask
 * auth-service (internal API) when the current value matters, e.g. for a notification.
 */
public record CurrentUser(UUID id, String email, String name, Role role) {

    public static CurrentUser from(Jwt jwt) {
        return new CurrentUser(
                UUID.fromString(jwt.getSubject()),
                jwt.getClaimAsString("email"),
                jwt.getClaimAsString("name"),
                Role.valueOf(jwt.getClaimAsString("role")));
    }

    public boolean is(Role r) {
        return role == r;
    }
}
