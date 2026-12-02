package com.bookstore.user;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

/** Issues and verifies HS256 JWTs. The secret is shared with the other services. */
public final class TokenService {
    public record Claims(int userId, String role, String jti) {
    }

    private final Algorithm algorithm;
    private final JWTVerifier verifier;
    private final int expiryMinutes;

    public TokenService(String secret, int expiryMinutes) {
        this.algorithm = Algorithm.HMAC256(secret);
        this.verifier = JWT.require(algorithm).build();
        this.expiryMinutes = expiryMinutes;
    }

    public String issue(int userId, String role, String jti) {
        Instant now = Instant.now();
        return JWT.create()
                .withSubject(String.valueOf(userId))
                .withClaim("role", role)
                .withJWTId(jti)
                .withIssuedAt(now)
                .withExpiresAt(now.plus(expiryMinutes, ChronoUnit.MINUTES))
                .sign(algorithm);
    }

    /** Empty if the signature is wrong, the token is expired, or it is malformed. */
    public Optional<Claims> verify(String token) {
        try {
            DecodedJWT jwt = verifier.verify(token);
            return Optional.of(new Claims(
                    Integer.parseInt(jwt.getSubject()),
                    jwt.getClaim("role").asString(),
                    jwt.getId()));
        } catch (JWTVerificationException | NumberFormatException e) {
            return Optional.empty();
        }
    }
}
