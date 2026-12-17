package com.retiantonio.websocket_service.component;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TokenVerifierTests {

    private static final String SECRET = "test-secret-that-is-at-least-32-bytes-long!!";
    private final TokenVerifier verifier = new TokenVerifier(SECRET);

    @Test
    void acceptsTokenSignedWithTheSharedSecret() {
        var user = verifier.verify(token(SECRET, "user-1", "CLIENT", 60_000)).orElseThrow();

        assertEquals("user-1", user.userId());
        assertEquals("CLIENT", user.role());
    }

    @Test
    void rejectsTokenSignedWithAnotherSecret() {
        assertTrue(verifier.verify(token("another-secret-that-is-at-least-32-bytes!!", "user-1", "CLIENT", 60_000)).isEmpty());
    }

    @Test
    void rejectsExpiredTokenUnknownRoleAndGarbage() {
        assertTrue(verifier.verify(token(SECRET, "user-1", "CLIENT", -1_000)).isEmpty());
        assertTrue(verifier.verify(token(SECRET, "user-1", "HACKER", 60_000)).isEmpty());
        assertTrue(verifier.verify("not-a-token").isEmpty());
    }

    private static String token(String secret, String subject, String role, long validForMs) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .subject(subject)
                .claim("role", role)
                .issuedAt(new Date(now - 2_000))
                .expiration(new Date(now + validForMs))
                .signWith(Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }
}
