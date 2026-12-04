package com.bookstore.client;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;

/** Display formatting shared by the apps. */
public final class Fmt {
    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a", Locale.US).withZone(ZoneId.systemDefault());

    private Fmt() {
    }

    public static String money(double amount) {
        return String.format(Locale.US, "$%,.2f", amount);
    }

    public static String money(BigDecimal amount) {
        return String.format(Locale.US, "$%,.2f", amount);
    }

    /** Formats a server timestamp such as 2026-12-03T18:00:00Z in the user's time zone. */
    public static String dateTime(String iso) {
        try {
            return DATE_TIME.format(Instant.parse(iso));
        } catch (DateTimeParseException | NullPointerException e) {
            return iso == null ? "" : iso;
        }
    }

    /** Five-star text such as ★★★★☆ for a rating from 0 to 5. */
    public static String stars(double rating) {
        int filled = (int) Math.max(0, Math.min(5, Math.round(rating)));
        return "★".repeat(filled) + "☆".repeat(5 - filled);
    }
}
