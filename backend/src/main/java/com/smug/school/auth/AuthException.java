package com.smug.school.auth;

import org.springframework.http.HttpStatus;

public class AuthException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final String title;

    public AuthException(HttpStatus status, String code, String title, String message) {
        super(message);
        this.status = status;
        this.code = code;
        this.title = title;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public String getTitle() {
        return title;
    }

    public static AuthException invalidCredentials() {
        return new AuthException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "Invalid credentials",
                "Invalid username or password.");
    }

    public static AuthException accountLocked() {
        return new AuthException(HttpStatus.UNAUTHORIZED, "ACCOUNT_LOCKED", "Account temporarily locked",
                "Too many failed sign-in attempts. Your account is temporarily locked for 15 minutes.");
    }

    public static AuthException unauthenticated() {
        return new AuthException(HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Unauthorized",
                "Authentication is required.");
    }

    public static AuthException passwordChangeRequired() {
        return new AuthException(HttpStatus.FORBIDDEN, "PASSWORD_CHANGE_REQUIRED", "Password change required",
                "You must change your password before accessing the application.");
    }

    public static AuthException weakPassword(String detail) {
        return new AuthException(HttpStatus.BAD_REQUEST, "WEAK_PASSWORD", "Password policy violation", detail);
    }

    public static AuthException invalidCurrentPassword() {
        return new AuthException(HttpStatus.BAD_REQUEST, "INVALID_CURRENT_PASSWORD", "Invalid current password",
                "The current password is incorrect.");
    }

    public static AuthException passwordReuse() {
        return new AuthException(HttpStatus.BAD_REQUEST, "PASSWORD_REUSE", "Password reuse",
                "The new password must be different from the current password.");
    }

    public static AuthException invalidRequest(String detail) {
        return new AuthException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "Bad Request", detail);
    }

    public static AuthException userNotFound() {
        return new AuthException(HttpStatus.NOT_FOUND, "USER_NOT_FOUND", "User not found",
                "No Administrator account exists with that username.");
    }
}
