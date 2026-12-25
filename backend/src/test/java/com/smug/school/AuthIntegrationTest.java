package com.smug.school;

import com.smug.school.auth.AppUser;
import com.smug.school.auth.AppUserRepository;
import com.smug.school.auth.AuthService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.ObjectMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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

    @Autowired
    private RequestMappingHandlerMapping requestMappingHandlerMapping;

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
    void everyProtectedEndpoint_rejectsAnonymousRequests_withoutReachingData() throws Exception {
        List<Endpoint> endpoints = protectedEndpoints();
        assertThat(endpoints).extracting(Endpoint::path)
                .contains(
                        "/api/v1/academic-years",
                        "/api/v1/curriculum",
                        "/api/v1/enrollments",
                        "/api/v1/levels",
                        "/api/v1/rooms",
                        "/api/v1/classes",
                        "/api/v1/staffing/overview",
                        "/api/v1/streams",
                        "/api/v1/students",
                        "/api/v1/subjects",
                        "/api/v1/teachers",
                        "/api/v1/teaching-assignments",
                        "/api/v1/auth/logout",
                        "/api/v1/auth/change-password");
        assertThat(endpoints).extracting(Endpoint::path)
                .doesNotContain("/api/v1/auth/login", "/api/v1/auth/session");

        Csrf csrf = csrf();
        for (Endpoint endpoint : endpoints) {
            MockHttpServletRequestBuilder request = request(endpoint.method(), concretePath(endpoint.path()))
                    .cookie(csrf.cookie())
                    .header("X-XSRF-TOKEN", csrf.token());
            addJsonBodyIfNeeded(request, endpoint.method());
            mockMvc.perform(request)
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                    .andExpect(jsonPath("$.detail").value("Authentication is required."));
        }
    }

    @Test
    void everyProtectedEndpoint_isForbiddenForNonAdminRoles_withoutLeakingData() throws Exception {
        List<Endpoint> endpoints = protectedEndpoints();
        Csrf csrf = csrf();
        for (String role : List.of("TEACHER", "STUDENT")) {
            for (Endpoint endpoint : endpoints) {
                MockHttpServletRequestBuilder request = request(endpoint.method(), concretePath(endpoint.path()))
                        .with(user("someone").roles(role))
                        .cookie(csrf.cookie())
                        .header("X-XSRF-TOKEN", csrf.token());
                addJsonBodyIfNeeded(request, endpoint.method());
                mockMvc.perform(request)
                        .andExpect(status().isForbidden())
                        .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                        .andExpect(jsonPath("$.detail").value("Access is denied."));
            }
        }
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

        MvcResult logoutResult = mockMvc.perform(post("/api/v1/auth/logout")
                        .session(session).cookie(csrf.cookie()).header("X-XSRF-TOKEN", csrf.token()))
                .andExpect(status().isNoContent())
                .andReturn();
        Cookie clearedSession = logoutResult.getResponse().getCookie("JSESSIONID");
        assertThat(clearedSession).isNotNull();
        assertThat(clearedSession.getMaxAge()).isZero();
        assertThat(clearedSession.isHttpOnly()).isTrue();
        assertThat(clearedSession.getAttribute("SameSite")).isEqualTo("Lax");

        mockMvc.perform(get("/api/v1/auth/session").session(session))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        login(USERNAME, INITIAL_PASSWORD, csrf, null)
                .andExpect(status().isOk());
    }

    @Test
    void seededAdministrator_canCompleteFirstLogin_accessEveryCollection_andLogout() throws Exception {
        AuthenticatedAdmin admin = loginAsAdministratorWithChangedPassword();

        mockMvc.perform(get("/api/v1/auth/session").session(admin.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(USERNAME))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.mustChangePassword").value(false));

        String yearLabel = "P14-" + UUID.randomUUID().toString().substring(0, 8);
        mockMvc.perform(post("/api/v1/academic-years")
                        .session(admin.session())
                        .cookie(admin.csrf().cookie())
                        .header("X-XSRF-TOKEN", admin.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "label", yearLabel,
                                "startDate", "2026-09-01",
                                "endDate", "2027-06-30"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.label").value(yearLabel));

        List<Endpoint> collectionGets = protectedEndpoints().stream()
                .filter(endpoint -> endpoint.method() == RequestMethod.GET)
                .filter(endpoint -> !endpoint.path().contains("{"))
                .toList();
        assertThat(collectionGets).extracting(Endpoint::path)
                .contains(
                        "/api/v1/academic-years",
                        "/api/v1/curriculum",
                        "/api/v1/enrollments",
                        "/api/v1/levels",
                        "/api/v1/rooms",
                        "/api/v1/classes",
                        "/api/v1/staffing/overview",
                        "/api/v1/streams",
                        "/api/v1/students",
                        "/api/v1/subjects",
                        "/api/v1/teachers",
                        "/api/v1/teaching-assignments");
        for (Endpoint endpoint : collectionGets) {
            mockMvc.perform(get(endpoint.path()).session(admin.session()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$").exists());
        }

        MvcResult logoutResult = mockMvc.perform(post("/api/v1/auth/logout")
                        .session(admin.session())
                        .cookie(admin.csrf().cookie())
                        .header("X-XSRF-TOKEN", admin.csrf().token()))
                .andExpect(status().isNoContent())
                .andReturn();
        assertThat(logoutResult.getResponse().getCookie("JSESSIONID")).isNotNull();

        for (Endpoint endpoint : collectionGets) {
            mockMvc.perform(get(endpoint.path()).session(admin.session()))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        }
    }

    @Test
    void invalidCsrfToken_onDataRequestChangesNothing_andValidTokenSucceeds() throws Exception {
        AuthenticatedAdmin admin = loginAsAdministratorWithChangedPassword();
        String label = "P14-" + UUID.randomUUID().toString().substring(0, 8);
        String requestJson = objectMapper.writeValueAsString(Map.of(
                "label", label,
                "startDate", "2026-09-01",
                "endDate", "2027-06-30"));
        int before = collectionSize("/api/v1/academic-years", admin.session());

        mockMvc.perform(post("/api/v1/academic-years")
                        .session(admin.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));
        assertThat(collectionSize("/api/v1/academic-years", admin.session())).isEqualTo(before);

        mockMvc.perform(post("/api/v1/academic-years")
                        .session(admin.session())
                        .cookie(admin.csrf().cookie())
                        .header("X-XSRF-TOKEN", "wrong-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CSRF_INVALID"));
        assertThat(collectionSize("/api/v1/academic-years", admin.session())).isEqualTo(before);

        mockMvc.perform(post("/api/v1/academic-years")
                        .session(admin.session())
                        .cookie(admin.csrf().cookie())
                        .header("X-XSRF-TOKEN", admin.csrf().token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.label").value(label));
        assertThat(collectionSize("/api/v1/academic-years", admin.session())).isEqualTo(before + 1);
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

    private List<Endpoint> protectedEndpoints() {
        List<Endpoint> endpoints = new ArrayList<>();
        requestMappingHandlerMapping.getHandlerMethods().forEach((mapping, handler) -> {
            Set<RequestMethod> methods = mapping.getMethodsCondition().getMethods();
            if (methods.isEmpty()) {
                methods = Set.of(RequestMethod.GET);
            }
            for (String pattern : mapping.getPatternValues()) {
                if (!pattern.startsWith("/api/")) {
                    continue;
                }
                if (pattern.equals("/api/v1/auth/login") || pattern.equals("/api/v1/auth/session")) {
                    continue;
                }
                for (RequestMethod method : methods) {
                    endpoints.add(new Endpoint(method, pattern));
                }
            }
        });
        endpoints.sort(Comparator.comparing(Endpoint::path)
                .thenComparing(endpoint -> endpoint.method().name()));
        assertThat(endpoints).isNotEmpty();
        return endpoints;
    }

    private String concretePath(String pattern) {
        return pattern.replaceAll("\\{[^}]+}", "1");
    }

    private MockHttpServletRequestBuilder request(RequestMethod method, String path) {
        return switch (method) {
            case GET -> get(path);
            case POST -> post(path);
            case PUT -> put(path);
            case PATCH -> patch(path);
            case DELETE -> delete(path);
            default -> throw new IllegalArgumentException("Unsupported HTTP method in auth guard test: " + method);
        };
    }

    private void addJsonBodyIfNeeded(MockHttpServletRequestBuilder request, RequestMethod method) {
        if (method == RequestMethod.POST || method == RequestMethod.PUT || method == RequestMethod.PATCH) {
            request.contentType(MediaType.APPLICATION_JSON).content("{}");
        }
    }

    private AuthenticatedAdmin loginAsAdministratorWithChangedPassword() throws Exception {
        Csrf initialCsrf = csrf();
        MockHttpSession initialSession = session(login(USERNAME, INITIAL_PASSWORD, initialCsrf, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(true))
                .andReturn());
        mockMvc.perform(post("/api/v1/auth/change-password")
                        .session(initialSession)
                        .cookie(initialCsrf.cookie())
                        .header("X-XSRF-TOKEN", initialCsrf.token())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(changePasswordJson(INITIAL_PASSWORD, CHANGED_PASSWORD)))
                .andExpect(status().isNoContent());

        Csrf csrf = csrf();
        MockHttpSession session = session(login(USERNAME, CHANGED_PASSWORD, csrf, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mustChangePassword").value(false))
                .andReturn());
        return new AuthenticatedAdmin(csrf, session);
    }

    private int collectionSize(String path, MockHttpSession session) throws Exception {
        MvcResult result = mockMvc.perform(get(path).session(session))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).size();
    }

    private Csrf csrf() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/v1/auth/session"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andReturn();
        Cookie cookie = result.getResponse().getCookie("XSRF-TOKEN");
        assertThat(cookie).isNotNull();
        assertThat(cookie.isHttpOnly()).isFalse();
        assertThat(cookie.getSecure()).isFalse();
        assertThat(cookie.getPath()).isEqualTo("/");
        assertThat(cookie.getAttribute("SameSite")).isEqualTo("Lax");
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

    private record Endpoint(RequestMethod method, String path) {
    }

    private record AuthenticatedAdmin(Csrf csrf, MockHttpSession session) {
    }
}
