package com.learnjava.skillswapapi.security;

import com.learnjava.skillswapapi.entity.Role;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SECRET = base64("test-secret-that-is-at-least-32-bytes!!");
    private static final long ONE_HOUR_MS = 3_600_000;

    private final JwtService jwtService = new JwtService(new JwtProperties(SECRET, ONE_HOUR_MS));
    private final AuthenticatedUser ann = new AuthenticatedUser(42L, "ann@example.com", "hash", Role.USER, true);

    @Test
    void issuedTokenParsesBackToTheUserId() {
        String token = jwtService.issueToken(ann);

        assertThat(jwtService.parseUserId(token)).contains(42L);
    }

    @Test
    void rejectsATokenWhoseContentWasChanged() {
        String token = jwtService.issueToken(ann);
        // A JWT is header.payload.signature; swapping a payload character breaks the signature
        String[] parts = token.split("\\.");
        char swapped = parts[1].charAt(5) == 'A' ? 'B' : 'A';
        String tampered = parts[0] + "." + parts[1].substring(0, 5) + swapped + parts[1].substring(6) + "." + parts[2];

        assertThat(jwtService.parseUserId(tampered)).isEmpty();
    }

    @Test
    void rejectsATokenSignedWithADifferentSecret() {
        JwtService otherServer = new JwtService(
                new JwtProperties(base64("a-completely-different-secret-of-32-bytes"), ONE_HOUR_MS));

        assertThat(jwtService.parseUserId(otherServer.issueToken(ann))).isEmpty();
    }

    @Test
    void rejectsAnExpiredToken() {
        // A negative lifetime gives a token that expired one second before it was issued
        JwtService expiring = new JwtService(new JwtProperties(SECRET, -1_000));

        assertThat(jwtService.parseUserId(expiring.issueToken(ann))).isEmpty();
    }

    @Test
    void rejectsGarbage() {
        assertThat(jwtService.parseUserId("not-a-jwt")).isEmpty();
        assertThat(jwtService.parseUserId("")).isEmpty();
    }

    @Test
    void refusesToStartWithAShortSecret() {
        assertThatThrownBy(() -> new JwtService(new JwtProperties(base64("too-short"), ONE_HOUR_MS)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("at least 32 bytes");
    }

    private static String base64(String raw) {
        return Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }
}
