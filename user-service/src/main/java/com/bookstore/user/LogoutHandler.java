package com.bookstore.user;

import com.sun.net.httpserver.HttpExchange;

import java.util.Map;

/** POST /logout: ends the caller's session, which revokes their token. */
final class LogoutHandler extends ApiHandler {
    private final Auth auth;
    private final SessionDao sessions;

    LogoutHandler(Auth auth, SessionDao sessions) {
        super("POST");
        this.auth = auth;
        this.sessions = sessions;
    }

    @Override
    protected void process(HttpExchange ex) throws Exception {
        Auth.Caller caller = auth.authenticate(ex);
        sessions.delete(caller.jti());
        Http.send(ex, 200, Map.of("message", "Logged out"));
    }
}
