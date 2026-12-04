package com.bookstore.client;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Base URLs of the three backend services, read from environment variables or the project's .env file. */
public record ServiceUrls(String user, String book, String order) {

    public static ServiceUrls load() {
        Map<String, String> file = readEnvFile();
        return new ServiceUrls(
                url("USER_SERVICE", "8081", file),
                url("BOOK_SERVICE", "5001", file),
                url("ORDER_SERVICE", "5002", file));
    }

    private static String url(String prefix, String defaultPort, Map<String, String> file) {
        String host = get(prefix + "_HOST", "127.0.0.1", file);
        String port = get(prefix + "_PORT", defaultPort, file);
        return "http://" + host + ":" + port;
    }

    private static String get(String key, String defaultValue, Map<String, String> file) {
        String env = System.getenv(key);
        if (env != null && !env.isBlank()) {
            return env;
        }
        String value = file.get(key);
        return (value == null || value.isEmpty()) ? defaultValue : value;
    }

    /** Looks for .env in the working directory and up to four parent directories. */
    private static Map<String, String> readEnvFile() {
        Map<String, String> values = new HashMap<>();
        Path dir = Path.of("").toAbsolutePath();
        for (int i = 0; i < 5 && dir != null; i++, dir = dir.getParent()) {
            Path candidate = dir.resolve(".env");
            if (Files.isRegularFile(candidate)) {
                try {
                    for (String line : Files.readAllLines(candidate, StandardCharsets.UTF_8)) {
                        String trimmed = line.strip();
                        int eq = trimmed.indexOf('=');
                        if (!trimmed.startsWith("#") && eq > 0) {
                            values.put(trimmed.substring(0, eq).strip(), trimmed.substring(eq + 1).strip());
                        }
                    }
                } catch (IOException e) {
                    throw new UncheckedIOException("Could not read " + candidate, e);
                }
                break;
            }
        }
        return values;
    }
}
