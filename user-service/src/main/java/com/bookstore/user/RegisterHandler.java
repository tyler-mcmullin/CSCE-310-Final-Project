package com.bookstore.user;

import com.sun.net.httpserver.HttpExchange;

import java.util.Map;

/** POST /register: creates a customer account. */
final class RegisterHandler extends ApiHandler {
    record Request(String username, String email, String password) {
    }

    private final UserDao users;

    RegisterHandler(UserDao users) {
        super("POST");
        this.users = users;
    }

    @Override
    protected void process(HttpExchange ex) throws Exception {
        Request req = Http.readJson(ex, Request.class);
        Validation.username(req.username());
        Validation.email(req.email());
        Validation.password(req.password());

        try {
            int id = users.create(req.username(), req.email(), PasswordHasher.hash(req.password()), "customer");
            Http.send(ex, 201, Map.of("id", id, "username", req.username(), "role", "customer"));
        } catch (UserDao.DuplicateException e) {
            throw new ApiException(409, e.getMessage());
        }
    }
}
