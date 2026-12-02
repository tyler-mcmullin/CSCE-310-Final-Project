package com.bookstore.user;

import at.favre.lib.crypto.bcrypt.BCrypt;

public final class PasswordHasher {
    private static final int COST = 10;
    private static final BCrypt.Hasher HASHER = BCrypt.withDefaults();
    private static final BCrypt.Verifyer VERIFYER = BCrypt.verifyer();
    private static final String DUMMY_HASH = hash("dummy-password-for-timing");

    private PasswordHasher() {
    }

    public static String hash(String password) {
        return HASHER.hashToString(COST, password.toCharArray());
    }

    public static boolean verify(String password, String hash) {
        return VERIFYER.verify(password.toCharArray(), hash).verified;
    }
    public static void burnTime(String password) {
        verify(password, DUMMY_HASH);
    }
}
