package com.bookstore.user;

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

public final class Validation {
    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9_.-]{3,50}$");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_PASSWORD_BYTES = 72; // bcrypt ignores anything past 72 bytes

    private Validation() {
    }

    public static void username(String username) {
        if (username == null || !USERNAME.matcher(username).matches()) {
            throw new ApiException(400, "Username must be 3-50 characters: letters, digits, '_', '.' or '-'");
        }
    }

    public static void email(String email) {
        if (email == null || email.length() > 255 || !EMAIL.matcher(email).matches()) {
            throw new ApiException(400, "A valid email address is required");
        }
    }

    public static void password(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new ApiException(400, "Password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new ApiException(400, "Password must be at most " + MAX_PASSWORD_BYTES + " bytes");
        }
    }
}
