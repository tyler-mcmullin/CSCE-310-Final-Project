package com.bookstore.user;

import com.sun.net.httpserver.HttpExchange;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

// POST /login: checks username and password then starts a session and returns a token
final class LoginHandler extends ApiHandler {
    record Request(String username, String password) {
    }

    private static final String BAD_CREDENTIALS = "Invalid username or password";

    private final UserDao users;
    private final SessionDao sessions;
    private final TokenService tokens;
    private final int expiryMinutes;

    LoginHandler(UserDao users, SessionDao sessions, TokenService tokens, int expiryMinutes) {
        super("POST");
        this.users = users;
        this.sessions = sessions;
        this.tokens = tokens;
        this.expiryMinutes = expiryMinutes;
    }

    @Override
    protected void process(HttpExchange ex) throws Exception {
        Request req = Http.readJson(ex, Request.class);
        if (req.username() == null || req.password() == null) {
            throw new ApiException(400, "Username and password are required");
        }

        Optional<User> found = users.findByUsername(req.username());
        if (found.isEmpty()) {
            PasswordHasher.burnTime(req.password());
            throw new ApiException(401, BAD_CREDENTIALS);
        }
        User user = found.get();
        if (!PasswordHasher.verify(req.password(), user.passwordHash())) {
            throw new ApiException(401, BAD_CREDENTIALS);
        }

        String jti = UUID.randomUUID().toString();
        sessions.create(jti, user.id(), expiryMinutes);
        String token = tokens.issue(user.id(), user.role(), jti);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("token", token);
        body.put("userId", user.id());
        body.put("username", user.username());
        body.put("role", user.role());
        Http.send(ex, 200, body);
    }
}
