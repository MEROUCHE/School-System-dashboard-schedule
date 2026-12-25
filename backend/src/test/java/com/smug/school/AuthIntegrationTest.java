package com.smug.school;

import com.smug.school.auth.AppUser;
import com.smug.school.auth.AppUserRepository;
import com.smug.school.auth.AuthService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SchoolIntegrationTest
@TestPropertySource(properties = {
        "app.admin.username=auth-admin",
        "app.admin.initial-password=Temp-Admin-Pass-2026!",
        "server.servlet.session.cookie.secure=false",
        "springdoc.api-docs.enabled=true",
        "springdoc.swagger-ui.enabled=true"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AuthIntegrationTest {

    private static final String USERNAME = "auth-admin";
    private static final String INITIAL_PASSWORD = "Temp-Admin-Pass-2026!";
    private static final String CHANGED_PASSWORD = "Changed-Admin-Pass-2026@";
    private static final String RESET_PASSWORD = "Reset-Admin-Pass-2026#";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AppUserRepository users;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AuthService authService;

    @BeforeEach
    void resetAdministrator() {
        AppUser admin = users.findByUsername(USERNAME).orElseThrow();
        admin.setPasswordHash(passwordEncoder.encode(INITIAL_PASSWORD));
        admin.setMustChangePassword(true);
        admin.setFailedLoginAttempts(0);
        admin.setLockedUntil(null);
        admin.setPasswordChangedAt(null);
        admin.setEnabled(true);
        users.save(admin);
    }

    @Test
    void bootstrap_createsHashedAdministrator_andLoginReturnsProfileWithoutHash() throws Exception {
        AppUser admin = users.findByUsername(USERNAME).orElseThrow();
        assertThat(admin.getPasswordHash()).startsWith("$2");
        assertThat(admin.getPasswordHash()).isNotEqualTo(INITIAL_PASSWORD);
        assertThat(admin.getRole()).isEqualTo("ADMIN");
        assertThat(admin.isEnabled()).isTrue();
        assertThat(admin.isMustChangePassword()).isTrue();
        assertThat(admin.getCreatedAt()).isNotNull();

        Csrf csrf = csrf();
        MvcResult result = login(USERNAME, INITIAL_PASSWORD, csrf, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(USERNAME))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn();
        assertThat(result.getRequest().getSession(false)).isNotNull();
    }

    @Test
    void unauthenticatedRequests_areRejected_andHealthRemainsPublic() throws Exception {
        mockMvc.perform(get("/api/v1/academic-years"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/api/v1/auth/session"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").exists());
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        mockMvc.perform(get("/api/v1/academic-years").with(user("someone").roles("TEACHER")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void wrongPassword_isGeneric_andCountsAttempts() throws Exception {
        Csrf csrf = csrf();
        login(USERNAME, "Wrong-Pass-2026!", csrf, null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.detail").value("Invalid username or password."))
                .andExpect(jsonPath("$.traceId").exists());
        login("does-not-exist", "Wrong-Pass-2026!", csrf, null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.detail").value("Invalid username or password."));
        AppUser admin = users.findByUsername(USERNAME).orElseThrow();
        assertThat(admin.getFailedLoginAttempts()).isEqualTo(1);
        assertThat(admin.getLockedUntil()).isNull();
    }

    @Test
    void missingOrInvalidCsrfToken_returns403_andChangesNothing() throws Exception {
        String loginJson = objectMapper.writeValueAsString(Map.of(
                "username", USERNAME, "password", INITIAL_PASSWORD));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType("application/json")
                        .content(loginJson))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));

        Csrf csrf = csrf();
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType("application/json")
                        .content(loginJson)
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", "wrong-token"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));

        AppUser admin = users.findByUsername(USERNAME).orElseThrow();
        assertThat(admin.getFailedLoginAttempts()).isZero();
    }

    @Test
    void forcedPasswordChange_blocksProtectedApi_andValidChangeRequiresFreshLogin() throws Exception {
        Csrf csrf = csrf();
        MvcResult loginResult = login(USERNAME, INITIAL_PASSWORD, csrf, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andReturn();
        MockHttpSession session = session(loginResult);

        mockMvc.perform(get("/api/v1/auth/session").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true));

        mockMvc.perform(get("/api/v1/academic-years").session(session))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PASSWORD_CHANGE_REQUIRED"));

        mockMvc.perform(post("/api/v1/auth/change-password")
                        .session(session).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                        .contentType("application/json")
                        .content(changePasswordJson("Wrong-Current-Pass-1!", CHANGED_PASSWORD)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CURRENT_PASSWORD"));

        mockMvc.perform(post("/api/v1/auth/change-password")
                        .session(session).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                        .contentType("application/json")
                        .content(changePasswordJson(INITIAL_PASSWORD, "short")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WEAK_PASSWORD"));

        mockMvc.perform(post("/api/v1/auth/change-password")
                        .session(session).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                        .contentType("application/json")
                        .content(changePasswordJson(INITIAL_PASSWORD, CHANGED_PASSWORD)))
                .andExpect(status().isNoContent());

        // The session used to change the password is invalidated.
        mockMvc.perform(get("/api/v1/auth/session").session(session))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        login(USERNAME, INITIAL_PASSWORD, csrf, null)
                .andExpect(status().isUnauthorized());
        MvcResult freshLogin = login(USERNAME, CHANGED_PASSWORD, csrf, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(false))
                .andReturn();
        MockHttpSession freshSession = session(freshLogin);

        mockMvc.perform(get("/api/v1/academic-years").session(freshSession))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/auth/session").session(freshSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(false));
        mockMvc.perform(get("/v3/api-docs").session(freshSession))
                .andExpect(status().isOk());
    }

    @Test
    void passwordChange_invalidatesOtherSessions_andResetInvalidatesActiveSessions() throws Exception {
        Csrf csrf = csrf();
        MockHttpSession sessionA = session(login(USERNAME, INITIAL_PASSWORD, csrf, null)
                .andExpect(status().isOk())
                .andReturn());
        MockHttpSession sessionB = session(login(USERNAME, INITIAL_PASSWORD, csrf, null)
                .andExpect(status().isOk())
                .andReturn());

        mockMvc.perform(post("/api/v1/auth/change-password")
                        .session(sessionA).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                        .contentType("application/json")
                        .content(changePasswordJson(INITIAL_PASSWORD, CHANGED_PASSWORD)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/auth/session").session(sessionB))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/api/v1/academic-years").session(sessionB))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));

        MockHttpSession sessionC = session(login(USERNAME, CHANGED_PASSWORD, csrf, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(false))
                .andReturn());
        mockMvc.perform(get("/api/v1/academic-years").session(sessionC))
                .andExpect(status().isOk());

        authService.resetPassword(USERNAME, RESET_PASSWORD);
        mockMvc.perform(get("/api/v1/auth/session").session(sessionC))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mockMvc.perform(get("/api/v1/academic-years").session(sessionC))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    @Test
    void logout_requiresCsrf_andInvalidatesSession() throws Exception {
        Csrf csrf = csrf();
        MvcResult loginResult = login(USERNAME, INITIAL_PASSWORD, csrf, null)
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = session(loginResult);

        mockMvc.perform(post("/api/v1/auth/logout").session(session))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));

        mockMvc.perform(post("/api/v1/auth/logout")
                        .session(session).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/auth/session").session(session))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        login(USERNAME, INITIAL_PASSWORD, csrf, null)
                .andExpect(status().isOk());
    }

    @Test
    void fiveFailedLogins_lockAccountFor15Minutes_andResetClearsBlock() throws Exception {
        Csrf csrf = csrf();
        for (int i = 0; i < 4; i++) {
            login(USERNAME, "Wrong-Pass-2026!", csrf, null)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        }
        login(USERNAME, "Wrong-Pass-2026!", csrf, null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"))
                .andExpect(jsonPath("$.detail").value(
                        "Too many failed sign-in attempts. Your account is temporarily locked for 15 minutes."));
        AppUser locked = users.findByUsername(USERNAME).orElseThrow();
        assertThat(locked.getFailedLoginAttempts()).isEqualTo(5);
        assertThat(locked.getLockedUntil()).isNotNull();
        Instant now = Instant.now();
        assertThat(Duration.between(now, locked.getLockedUntil())).isBetween(Duration.ofMinutes(14), Duration.ofMinutes(16));

        // Even the correct password is rejected while locked, with a clear lock message.
        login(USERNAME, INITIAL_PASSWORD, csrf, null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"))
                .andExpect(jsonPath("$.detail").value(
                        "Too many failed sign-in attempts. Your account is temporarily locked for 15 minutes."));

        // The server-side reset procedure clears the lock and forces a change at next login.
        authService.resetPassword(USERNAME, RESET_PASSWORD);
        AppUser reset = users.findByUsername(USERNAME).orElseThrow();
        assertThat(reset.getFailedLoginAttempts()).isZero();
        assertThat(reset.getLockedUntil()).isNull();
        assertThat(reset.isMustChangePassword()).isTrue();

        login(USERNAME, INITIAL_PASSWORD, csrf, null)
                .andExpect(status().isUnauthorized());
        login(USERNAME, RESET_PASSWORD, csrf, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true));
    }

    @Test
    void successfulLogin_resetsFailedAttempts_soLimitRequiresFiveConsecutiveFailures() throws Exception {
        Csrf csrf = csrf();
        for (int i = 0; i < 4; i++) {
            login(USERNAME, "Wrong-Pass-2026!", csrf, null)
                    .andExpect(status().isUnauthorized());
        }
        assertThat(users.findByUsername(USERNAME).orElseThrow().getFailedLoginAttempts()).isEqualTo(4);

        login(USERNAME, INITIAL_PASSWORD, csrf, null)
                .andExpect(status().isOk());
        assertThat(users.findByUsername(USERNAME).orElseThrow().getFailedLoginAttempts()).isZero();

        login(USERNAME, "Wrong-Pass-2026!", csrf, null)
                .andExpect(status().isUnauthorized());
        AppUser admin = users.findByUsername(USERNAME).orElseThrow();
        assertThat(admin.getFailedLoginAttempts()).isEqualTo(1);
        assertThat(admin.getLockedUntil()).isNull();
    }

    @Test
    void passwordChange_rejectsReuse_andResetRejectsWeakPassword() throws Exception {
        Csrf csrf = csrf();
        MvcResult loginResult = login(USERNAME, INITIAL_PASSWORD, csrf, null)
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession session = session(loginResult);

        mockMvc.perform(post("/api/v1/auth/change-password")
                        .session(session).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                        .contentType("application/json")
                        .content(changePasswordJson(INITIAL_PASSWORD, INITIAL_PASSWORD)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PASSWORD_REUSE"));

        mockMvc.perform(post("/api/v1/auth/change-password")
                        .session(session).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token())
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> authService.resetPassword(USERNAME, "weak"))
                .hasMessageContaining("Password must be between");
        AppUser admin = users.findByUsername(USERNAME).orElseThrow();
        assertThat(admin.isMustChangePassword()).isTrue();
        assertThat(passwordEncoder.matches(INITIAL_PASSWORD, admin.getPasswordHash())).isTrue();
    }

    @Test
    void resetCommand_readsUsernameAndPasswordFromStdin_clearsLockAndForcesChange() throws Exception {
        Csrf csrf = csrf();
        for (int i = 0; i < 5; i++) {
            login(USERNAME, "Wrong-Pass-2026!", csrf, null)
                    .andExpect(status().isUnauthorized());
        }
        assertThat(users.findByUsername(USERNAME).orElseThrow().getLockedUntil()).isNotNull();

        java.io.InputStream originalIn = System.in;
        try {
            System.setIn(new java.io.ByteArrayInputStream(
                    (USERNAME + "\n" + RESET_PASSWORD + "\n").getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            new com.smug.school.auth.PasswordResetRunner(authService)
                    .run(new org.springframework.boot.DefaultApplicationArguments("--reset-admin-password"));
        } finally {
            System.setIn(originalIn);
        }

        AppUser reset = users.findByUsername(USERNAME).orElseThrow();
        assertThat(reset.getFailedLoginAttempts()).isZero();
        assertThat(reset.getLockedUntil()).isNull();
        assertThat(reset.isMustChangePassword()).isTrue();
        assertThat(passwordEncoder.matches(INITIAL_PASSWORD, reset.getPasswordHash())).isFalse();
        assertThat(passwordEncoder.matches(RESET_PASSWORD, reset.getPasswordHash())).isTrue();

        login(USERNAME, INITIAL_PASSWORD, csrf, null)
                .andExpect(status().isUnauthorized());
        login(USERNAME, RESET_PASSWORD, csrf, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true));
    }

    private Csrf csrf() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/auth/session"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andReturn();
        Cookie cookie = result.getResponse().getCookie("XSRF-TOKEN");
        assertThat(cookie).isNotNull();
        assertThat(cookie.isHttpOnly()).isFalse();
        return new Csrf(cookie, cookie.getValue());
    }

    private org.springframework.test.web.servlet.ResultActions login(String username, String password,
                                                                     Csrf csrf, MockHttpSession session) throws Exception {
        var request = post("/api/v1/auth/login")
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of("username", username, "password", password)))
                .cookie(csrf.cookie())
                .header("X-XSRF-TOKEN", csrf.token());
        if (session != null) {
            request.session(session);
        }
        return mockMvc.perform(request);
    }

    private MockHttpSession session(MvcResult result) {
        jakarta.servlet.http.HttpSession session = result.getRequest().getSession(false);
        assertThat(session).isInstanceOf(MockHttpSession.class);
        return (MockHttpSession) session;
    }

    private String changePasswordJson(String currentPassword, String newPassword) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "currentPassword", currentPassword, "newPassword", newPassword));
    }

    private record Csrf(Cookie cookie, String token) {
    }
}
