package com.smug.school.auth;

import java.security.Principal;
import java.time.Instant;

public record AdminPrincipal(Long id, String username, String role, boolean mustChangePassword,
                             Instant passwordChangedAt) implements Principal {

    @Override
    public String getName() {
        return username;
    }
}
