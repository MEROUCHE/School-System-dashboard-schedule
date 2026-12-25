package com.smug.school;

import com.smug.school.auth.AdminBootstrapService;
import com.smug.school.auth.AppUser;
import com.smug.school.auth.AppUserRepository;
import com.smug.school.auth.PasswordPolicy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SchoolIntegrationTest
@TestPropertySource(properties = {
        "app.admin.username=bootstrap-admin",
        "app.admin.initial-password=Initial-Admin-Pass-2026$",
        "server.servlet.session.cookie.secure=false"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class AdminBootstrapIntegrationTest {

    private static final String USERNAME = "bootstrap-admin";
    private static final String INITIAL_PASSWORD = "Initial-Admin-Pass-2026$";
    private static final String VALID_NEW_PASSWORD = "Valid-Admin-Pass-2026!";

    @Autowired
    private AppUserRepository users;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PasswordPolicy passwordPolicy;

    @Autowired
    private Clock clock;

    @BeforeEach
    void seedKnownAdministrator() {
        users.deleteAll();
        new AdminBootstrapService(users, passwordEncoder, passwordPolicy, clock, USERNAME, INITIAL_PASSWORD)
                .bootstrapIfNeeded();
    }

    @Test
    void existingAdministrator_allowsStartupWhenInitialPasswordIsRemoved() {
        AppUser before = users.findByUsername(USERNAME).orElseThrow();
        String hashBefore = before.getPasswordHash();
        assertThat(hashBefore).startsWith("$2");
        assertThat(hashBefore).isNotEqualTo(INITIAL_PASSWORD);
        assertThat(before.isMustChangePassword()).isTrue();

        AdminBootstrapService withoutPassword =
                new AdminBootstrapService(users, passwordEncoder, passwordPolicy, clock, USERNAME, "");
        assertThatCode(withoutPassword::bootstrapIfNeeded).doesNotThrowAnyException();

        AdminBootstrapService withoutAnyBootstrapValues =
                new AdminBootstrapService(users, passwordEncoder, passwordPolicy, clock, "", "");
        assertThatCode(withoutAnyBootstrapValues::bootstrapIfNeeded).doesNotThrowAnyException();

        AdminBootstrapService changedBootstrapValues =
                new AdminBootstrapService(users, passwordEncoder, passwordPolicy, clock, USERNAME,
                        "Different-Admin-Pass-2026#");
        assertThatCode(changedBootstrapValues::bootstrapIfNeeded).doesNotThrowAnyException();

        AppUser after = users.findByUsername(USERNAME).orElseThrow();
        assertThat(users.count()).isEqualTo(1);
        assertThat(after.getId()).isEqualTo(before.getId());
        assertThat(after.getPasswordHash()).isEqualTo(hashBefore);
        assertThat(after.isMustChangePassword()).isTrue();
    }

    @Test
    void emptyDatabase_rejectsMissingOrWeakBootstrapValues_withoutLeakingPassword() {
        users.deleteAll();

        AdminBootstrapService missing =
                new AdminBootstrapService(users, passwordEncoder, passwordPolicy, clock, "new-admin", "");
        assertThatThrownBy(missing::bootstrapIfNeeded)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_INITIAL_PASSWORD")
                .hasMessageContaining("missing");
        assertThat(users.count()).isZero();

        String weakPassword = "short";
        AdminBootstrapService weak =
                new AdminBootstrapService(users, passwordEncoder, passwordPolicy, clock, "new-admin", weakPassword);
        assertThatThrownBy(weak::bootstrapIfNeeded)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_INITIAL_PASSWORD")
                .hasMessageContaining("password policy")
                .hasMessageNotContaining(weakPassword);
        assertThat(users.count()).isZero();

        AdminBootstrapService valid =
                new AdminBootstrapService(users, passwordEncoder, passwordPolicy, clock, "new-admin", VALID_NEW_PASSWORD);
        valid.bootstrapIfNeeded();
        assertThat(users.count()).isEqualTo(1);
        AppUser created = users.findByUsername("new-admin").orElseThrow();
        assertThat(created.getPasswordHash()).startsWith("$2");
        assertThat(created.getPasswordHash()).isNotEqualTo(VALID_NEW_PASSWORD);
        assertThat(created.isMustChangePassword()).isTrue();
        assertThat(created.isEnabled()).isTrue();
        assertThat(created.getRole()).isEqualTo("ADMIN");
    }
}
