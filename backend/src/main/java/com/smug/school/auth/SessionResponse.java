package com.smug.school.auth;

public record SessionResponse(String username, String role, boolean mustChangePassword) {

    public static SessionResponse from(AdminPrincipal principal) {
        return new SessionResponse(principal.username(), principal.role(), principal.mustChangePassword());
    }
}
