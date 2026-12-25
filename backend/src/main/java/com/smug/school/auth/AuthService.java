package com.smug.school.auth;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

@Service
public class AuthService {

    public static final int MAX_FAILED_ATTEMPTS = 5;
    public static final Duration LOCKOUT_DURATION = Duration.ofMinutes(15);
    private static final String ADMIN_ROLE = "ADMIN";

    private final AppUserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final Clock clock;

    public AuthService(AppUserRepository repository, PasswordEncoder passwordEncoder,
                       PasswordPolicy passwordPolicy, Clock clock) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.clock = clock;
    }

    @Transactional(noRollbackFor = AuthException.class)
    public AdminPrincipal login(String username, String password) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw AuthException.invalidCredentials();
        }
        AppUser user = repository.findByUsernameForUpdate(username.trim())
                .orElseThrow(AuthException::invalidCredentials);
        if (!user.isEnabled() || !ADMIN_ROLE.equals(user.getRole())) {
            throw AuthException.invalidCredentials();
        }

        Instant now = clock.instant();
        if (user.getLockedUntil() != null) {
            if (now.isBefore(user.getLockedUntil())) {
                throw AuthException.accountLocked();
            }
            user.setFailedLoginAttempts(0);
            user.setLockedUntil(null);
        }

        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            int attempts = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(attempts);
            if (attempts >= MAX_FAILED_ATTEMPTS) {
                user.setLockedUntil(now.plus(LOCKOUT_DURATION));
                repository.save(user);
                throw AuthException.accountLocked();
            }
            repository.save(user);
            throw AuthException.invalidCredentials();
        }

        if (user.getFailedLoginAttempts() != 0 || user.getLockedUntil() != null) {
            user.setFailedLoginAttempts(0);
            user.setLockedUntil(null);
            repository.save(user);
        }
        return toPrincipal(user);
    }

    @Transactional(readOnly = true)
    public AdminPrincipal verifySession(AdminPrincipal sessionPrincipal) {
        if (sessionPrincipal == null || sessionPrincipal.id() == null) {
            throw AuthException.unauthenticated();
        }
        AppUser user = repository.findById(sessionPrincipal.id()).orElseThrow(AuthException::unauthenticated);
        if (!user.isEnabled() || !ADMIN_ROLE.equals(user.getRole())
                || !Objects.equals(user.getPasswordChangedAt(), sessionPrincipal.passwordChangedAt())) {
            throw AuthException.unauthenticated();
        }
        return toPrincipal(user);
    }

    @Transactional
    public void changePassword(Long userId, String currentPassword, String newPassword) {
        if (currentPassword == null || currentPassword.isEmpty()) {
            throw AuthException.invalidRequest("Current password is required.");
        }
        AppUser user = repository.findByIdForUpdate(userId).orElseThrow(AuthException::unauthenticated);
        if (!user.isEnabled() || !ADMIN_ROLE.equals(user.getRole())) {
            throw AuthException.unauthenticated();
        }
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw AuthException.invalidCurrentPassword();
        }
        passwordPolicy.validate(user.getUsername(), newPassword);
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw AuthException.passwordReuse();
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(false);
        user.setPasswordChangedAt(clock.instant());
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        repository.save(user);
    }

    @Transactional
    public void resetPassword(String username, String newPassword) {
        if (username == null || username.isBlank()) {
            throw AuthException.invalidRequest("Username is required.");
        }
        AppUser user = repository.findByUsernameForUpdate(username.trim())
                .orElseThrow(AuthException::userNotFound);
        passwordPolicy.validate(user.getUsername(), newPassword);
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        user.setMustChangePassword(true);
        user.setPasswordChangedAt(clock.instant());
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        repository.save(user);
    }

    private AdminPrincipal toPrincipal(AppUser user) {
        return new AdminPrincipal(user.getId(), user.getUsername(), user.getRole(),
                user.isMustChangePassword(), user.getPasswordChangedAt());
    }
}
