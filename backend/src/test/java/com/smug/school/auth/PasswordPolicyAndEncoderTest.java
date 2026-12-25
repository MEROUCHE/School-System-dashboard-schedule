package com.smug.school.auth;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PasswordPolicyAndEncoderTest {

    private final PasswordPolicy policy = new PasswordPolicy();

    @Test
    void acceptsStrongPasswords_includingMaximumLengthAndMultibyteCharacters() {
        assertThatCode(() -> policy.validate("admin", "Strong-Pass-2026!"))
                .doesNotThrowAnyException();
        String maxLength = "A".repeat(100) + "a".repeat(26) + "1!";
        assertThat(maxLength).hasSize(PasswordPolicy.MAX_LENGTH);
        assertThatCode(() -> policy.validate("admin", maxLength))
                .doesNotThrowAnyException();
        assertThatCode(() -> policy.validate("admin", "É".repeat(12) + "aA1!"))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsMissingShortTooLongAndWeakCompositionPasswords() {
        assertThatThrownBy(() -> policy.validate("admin", null)).hasMessageContaining("required");
        assertThatThrownBy(() -> policy.validate("admin", "")).hasMessageContaining("required");
        assertThatThrownBy(() -> policy.validate("admin", "Short-Aa1!"))
                .hasMessageContaining("between 12 and 128");
        assertThatThrownBy(() -> policy.validate("admin", "A".repeat(126) + "a1!"))
                .hasMessageContaining("between 12 and 128");
        assertThatThrownBy(() -> policy.validate("admin", "lowercase-pass-2026!"))
                .hasMessageContaining("uppercase, lowercase, digit and symbol");
        assertThatThrownBy(() -> policy.validate("admin", "UPPERCASE-PASS-2026!"))
                .hasMessageContaining("uppercase, lowercase, digit and symbol");
        assertThatThrownBy(() -> policy.validate("admin", "No-Digits-Pass-Only!"))
                .hasMessageContaining("uppercase, lowercase, digit and symbol");
        assertThatThrownBy(() -> policy.validate("admin", "NoSymbolPass2026"))
                .hasMessageContaining("uppercase, lowercase, digit and symbol");
    }

    @Test
    void rejectsWhitespaceAndUsernameContainingPasswords() {
        assertThatThrownBy(() -> policy.validate("admin", "Strong Pass-2026!"))
                .hasMessageContaining("whitespace");
        assertThatThrownBy(() -> policy.validate("admin", "Strong\u00A0Pass-2026!"))
                .hasMessageContaining("whitespace");
        assertThatThrownBy(() -> policy.validate("AdminUser", "My-adminuser-Pass-2026!"))
                .hasMessageContaining("username");
    }

    @Test
    void prehashedBcrypt_handlesLongAndMultibytePasswordsWithoutTruncation() {
        PreHashedBCryptPasswordEncoder encoder = new PreHashedBCryptPasswordEncoder(4);
        String maxLength = "A".repeat(100) + "a".repeat(26) + "1!";
        String encoded = encoder.encode(maxLength);
        assertThat(encoded).startsWith("$2");
        assertThat(encoded).isNotEqualTo(maxLength);
        assertThat(encoder.matches(maxLength, encoded)).isTrue();
        assertThat(encoder.matches(maxLength + "x", encoded)).isFalse();

        String multibyte = "É".repeat(100) + "aA1!";
        String multibyteHash = encoder.encode(multibyte);
        assertThat(encoder.matches(multibyte, multibyteHash)).isTrue();
        assertThat(encoder.matches(multibyte + "x", multibyteHash)).isFalse();
    }
}
