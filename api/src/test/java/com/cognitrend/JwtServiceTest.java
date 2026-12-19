package com.cognitrend;

import com.cognitrend.security.JwtService;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-unit-test-secret-1234";

    @Test
    void roundTripReturnsUserId() {
        JwtService jwt = new JwtService(SECRET, 5);
        UUID id = UUID.randomUUID();
        assertEquals(id, jwt.validate(jwt.generate(id, "dean")).orElseThrow());
    }

    @Test
    void tamperedTokenIsRejected() {
        JwtService jwt = new JwtService(SECRET, 5);
        String token = jwt.generate(UUID.randomUUID(), "dean");
        assertTrue(jwt.validate(token.substring(0, token.length() - 2) + "xx").isEmpty());
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        String token = new JwtService("another-secret-another-secret-123456", 5).generate(UUID.randomUUID(), "x");
        assertTrue(new JwtService(SECRET, 5).validate(token).isEmpty());
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService jwt = new JwtService(SECRET, -1);
        assertTrue(jwt.validate(jwt.generate(UUID.randomUUID(), "dean")).isEmpty());
    }

    @Test
    void shortSecretFailsFast() {
        assertThrows(IllegalArgumentException.class, () -> new JwtService("too-short", 5));
    }
}
