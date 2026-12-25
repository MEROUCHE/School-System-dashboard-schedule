package com.smug.school.auth;

import java.util.Locale;

public class PasswordPolicy {

    public static final int MIN_LENGTH = 12;
    public static final int MAX_LENGTH = 128;

    public void validate(String username, String password) {
        if (password == null || password.isEmpty()) {
            throw AuthException.weakPassword("Password is required.");
        }
        if (password.length() < MIN_LENGTH || password.length() > MAX_LENGTH) {
            throw AuthException.weakPassword("Password must be between " + MIN_LENGTH + " and " + MAX_LENGTH + " characters.");
        }
        if (password.chars().anyMatch(ch -> Character.isWhitespace(ch) || Character.isSpaceChar(ch))) {
            throw AuthException.weakPassword("Password must not contain whitespace.");
        }
        boolean upper = password.chars().anyMatch(Character::isUpperCase);
        boolean lower = password.chars().anyMatch(Character::isLowerCase);
        boolean digit = password.chars().anyMatch(Character::isDigit);
        boolean symbol = password.chars().anyMatch(ch -> !Character.isLetterOrDigit(ch));
        if (!(upper && lower && digit && symbol)) {
            throw AuthException.weakPassword("Password must contain uppercase, lowercase, digit and symbol characters.");
        }
        if (username != null && !username.isBlank()
                && password.toLowerCase(Locale.ROOT).contains(username.trim().toLowerCase(Locale.ROOT))) {
            throw AuthException.weakPassword("Password must not contain the username.");
        }
    }
}
