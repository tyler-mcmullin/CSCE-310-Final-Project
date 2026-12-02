package com.bookstore.user;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** JSON request and response helpers. */
final class Http {
    private static final Gson GSON = new Gson();
    private static final int MAX_BODY_BYTES = 64 * 1024;

    private Http() {
    }

    static <T> T readJson(HttpExchange ex, Class<T> type) {
        byte[] bytes;
        try (InputStream in = ex.getRequestBody()) {
            bytes = in.readNBytes(MAX_BODY_BYTES + 1);
        } catch (IOException e) {
            throw new ApiException(400, "Could not read request body");
        }
        if (bytes.length > MAX_BODY_BYTES) {
            throw new ApiException(413, "Request body too large");
        }
        if (bytes.length == 0) {
            throw new ApiException(400, "Request body is required");
        }
        try {
            T value = GSON.fromJson(new String(bytes, StandardCharsets.UTF_8), type);
            if (value == null) {
                throw new ApiException(400, "Request body is required");
            }
            return value;
        } catch (JsonParseException e) {
            throw new ApiException(400, "Malformed JSON");
        }
    }

    static void send(HttpExchange ex, int status, Object body) throws IOException {
        byte[] bytes = GSON.toJson(body).getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = ex.getResponseBody()) {
            out.write(bytes);
        }
    }

    /** The token from an "Authorization: Bearer ..." header, or null if absent. */
    static String bearerToken(HttpExchange ex) {
        String header = ex.getRequestHeaders().getFirst("Authorization");
        if (header == null || !header.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return null;
        }
        String token = header.substring(7).strip();
        return token.isEmpty() ? null : token;
    }
}
