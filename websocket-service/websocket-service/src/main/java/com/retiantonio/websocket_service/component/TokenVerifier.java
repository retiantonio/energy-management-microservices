package com.retiantonio.websocket_service.component;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

@Component
public class TokenVerifier {

    private final SecretKey key;

    public TokenVerifier(@Value("${jwt.secret}") String secret) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    public Optional<ConnectedUser> verify(String token) {
        try {
            Claims claims = Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
            String role = claims.get("role", String.class);
            if (claims.getSubject() == null || !("ADMIN".equals(role) || "CLIENT".equals(role))) {
                return Optional.empty();
            }
            return Optional.of(new ConnectedUser(claims.getSubject(), role));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public record ConnectedUser(String userId, String role) {
        public boolean isAdmin() {
            return "ADMIN".equals(role);
        }
    }
}
