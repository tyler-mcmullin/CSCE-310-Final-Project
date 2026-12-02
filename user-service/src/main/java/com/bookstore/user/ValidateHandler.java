package com.bookstore.user;

import com.sun.net.httpserver.HttpExchange;

import java.util.LinkedHashMap;
import java.util.Map;

/** GET /validate: lets the other services check a token and learn who it belongs to. */
final class ValidateHandler extends ApiHandler {
    private final Auth auth;

    ValidateHandler(Auth auth) {
        super("GET");
        this.auth = auth;
    }

    @Override
    protected void process(HttpExchange ex) throws Exception {
        User user = auth.authenticate(ex).user();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("valid", true);
        body.put("userId", user.id());
        body.put("username", user.username());
        body.put("role", user.role());
        Http.send(ex, 200, body);
    }
}
