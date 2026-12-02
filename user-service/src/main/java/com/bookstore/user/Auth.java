package com.bookstore.user;

import com.sun.net.httpserver.HttpExchange;

import java.sql.SQLException;

/** Resolves the caller from the bearer token and the sessions table. */
final class Auth {
    record Caller(User user, String jti) {
    }

    private final TokenService tokens;
    private final SessionDao sessions;

    Auth(TokenService tokens, SessionDao sessions) {
        this.tokens = tokens;
        this.sessions = sessions;
    }

    Caller authenticate(HttpExchange ex) throws SQLException {
        String token = Http.bearerToken(ex);
        if (token == null) {
            throw new ApiException(401, "Missing token");
        }
        TokenService.Claims claims = tokens.verify(token)
                .orElseThrow(() -> new ApiException(401, "Invalid or expired token"));
        User user = sessions.findActiveUser(claims.jti())
                .filter(u -> u.id() == claims.userId())
                .orElseThrow(() -> new ApiException(401, "Session has ended"));
        return new Caller(user, claims.jti());
    }
}
