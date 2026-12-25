package com.smug.school.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

@Service
public class AdminBootstrapService {

    private static final int MAX_USERNAME_LENGTH = 100;

    private final AppUserRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final Clock clock;
    private final String adminUsername;
    private final String adminInitialPassword;

    public AdminBootstrapService(AppUserRepository repository, PasswordEncoder passwordEncoder,
                                 PasswordPolicy passwordPolicy, Clock clock,
                                 @Value("${app.admin.username:}") String adminUsername,
                                 @Value("${app.admin.initial-password:}") String adminInitialPassword) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.clock = clock;
        this.adminUsername = adminUsername;
        this.adminInitialPassword = adminInitialPassword;
    }

    @Transactional
    public void bootstrapIfNeeded() {
        // Once any Administrator exists, bootstrap environment values are ignored and may be removed.
        if (repository.count() > 0) {
            return;
        }
        if (adminUsername == null || adminUsername.isBlank()) {
            throw new IllegalStateException(
                    "Cannot bootstrap Administrator: ADMIN_USERNAME is missing. Set ADMIN_USERNAME and ADMIN_INITIAL_PASSWORD in .env.");
        }
        String username = adminUsername.trim();
        if (username.length() > MAX_USERNAME_LENGTH) {
            throw new IllegalStateException(
                    "Cannot bootstrap Administrator: ADMIN_USERNAME must be at most " + MAX_USERNAME_LENGTH + " characters.");
        }
        if (adminInitialPassword == null || adminInitialPassword.isEmpty()) {
            throw new IllegalStateException(
                    "Cannot bootstrap Administrator: ADMIN_INITIAL_PASSWORD is missing. Set ADMIN_USERNAME and ADMIN_INITIAL_PASSWORD in .env.");
        }
        try {
            passwordPolicy.validate(username, adminInitialPassword);
        } catch (AuthException ex) {
            throw new IllegalStateException(
                    "Cannot bootstrap Administrator: ADMIN_INITIAL_PASSWORD does not meet the password policy: " + ex.getMessage());
        }

        Instant now = clock.instant();
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPasswordHash(passwordEncoder.encode(adminInitialPassword));
        user.setRole("ADMIN");
        user.setEnabled(true);
        user.setMustChangePassword(true);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);
        user.setPasswordChangedAt(null);
        user.setCreatedAt(now);
        repository.save(user);
    }
}
