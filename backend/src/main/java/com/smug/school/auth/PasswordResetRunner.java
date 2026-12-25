package com.smug.school.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Server-side password reset mode: java -jar app.jar --reset-admin-password
 * Reads the username on the first stdin line and the new temporary password on the second.
 */
@Component
public class PasswordResetRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetRunner.class);

    private final AuthService authService;

    public PasswordResetRunner(AuthService authService) {
        this.authService = authService;
    }

    public static boolean isResetMode(ApplicationArguments args) {
        return args.containsOption("reset-admin-password")
                || args.getSourceArgs() != null
                && java.util.Arrays.asList(args.getSourceArgs()).contains("--reset-admin-password");
    }

    @Override
    public void run(ApplicationArguments args) throws IOException {
        if (!isResetMode(args)) {
            return;
        }
        BufferedReader reader = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        String username = reader.readLine();
        String password = reader.readLine();
        if (username == null || password == null) {
            throw new IllegalStateException("Password reset expects the username and new temporary password on stdin.");
        }
        try {
            authService.resetPassword(username, password);
        } catch (AuthException ex) {
            throw new IllegalStateException("Password reset failed: " + ex.getMessage(), ex);
        }
        log.info("Administrator password reset completed; a password change is required at next login.");
    }
}
