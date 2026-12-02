package com.bookstore.user;

import com.sun.net.httpserver.HttpExchange;

import java.util.LinkedHashMap;
import java.util.Map;

/** GET /me: the caller's own profile. */
final class MeHandler extends ApiHandler {
    private final Auth auth;

    MeHandler(Auth auth) {
        super("GET");
        this.auth = auth;
    }

    @Override
    protected void process(HttpExchange ex) throws Exception {
        User user = auth.authenticate(ex).user();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", user.id());
        body.put("username", user.username());
        body.put("email", user.email());
        body.put("role", user.role());
        body.put("createdAt", user.createdAt());
        Http.send(ex, 200, body);
    }
}
