package com.cognitrend;

import com.cognitrend.trend.MlClient;
import com.cognitrend.trend.MlScore;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;

/** Full stack against a real PostgreSQL (Testcontainers); only the ML service is mocked. Needs Docker. */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired TestRestTemplate rest;
    @MockBean MlClient ml;

    private String registerAndGetToken() {
        String username = "user_" + UUID.randomUUID().toString().substring(0, 8);
        ResponseEntity<Map<String, Object>> res = rest.exchange("/api/auth/register", HttpMethod.POST,
                new HttpEntity<>(Map.of("username", username, "password", "correct-horse-battery")),
                new ParameterizedTypeReference<>() {});
        assertEquals(HttpStatus.CREATED, res.getStatusCode());
        return (String) res.getBody().get("token");
    }

    private HttpHeaders bearer(String token) {
        HttpHeaders h = new HttpHeaders();
        h.setBearerAuth(token);
        return h;
    }

    private void postSession(String token, double rt) {
        var body = Map.of("gameType", "memory", "reactionMs", rt, "accuracy", 0.9,
                "completionSec", 60.0, "rtStd", 150.0);
        ResponseEntity<Map> res = rest.exchange("/api/sessions", HttpMethod.POST,
                new HttpEntity<>(body, bearer(token)), Map.class);
        assertEquals(HttpStatus.CREATED, res.getStatusCode());
    }

    @Test
    void endpointsRequireAuthentication() {
        assertEquals(HttpStatus.UNAUTHORIZED, rest.getForEntity("/api/trend", String.class).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, rest.getForEntity("/api/sessions", String.class).getStatusCode());
    }

    @Test
    void duplicateUsernameIsRejectedAndBadLoginIs401() {
        String username = "dup_" + UUID.randomUUID().toString().substring(0, 8);
        var body = Map.of("username", username, "password", "correct-horse-battery");
        assertEquals(HttpStatus.CREATED, rest.postForEntity("/api/auth/register", body, Map.class).getStatusCode());
        assertEquals(HttpStatus.CONFLICT, rest.postForEntity("/api/auth/register", body, Map.class).getStatusCode());
        var wrong = Map.of("username", username, "password", "not-the-password");
        assertEquals(HttpStatus.UNAUTHORIZED, rest.postForEntity("/api/auth/login", wrong, Map.class).getStatusCode());
    }

    @Test
    void invalidSessionIsRejectedWith400() {
        String token = registerAndGetToken();
        var bad = Map.of("gameType", "memory", "reactionMs", 800.0, "accuracy", 1.7,
                "completionSec", 60.0, "rtStd", 150.0);
        ResponseEntity<Map> res = rest.exchange("/api/sessions", HttpMethod.POST,
                new HttpEntity<>(bad, bearer(token)), Map.class);
        assertEquals(HttpStatus.BAD_REQUEST, res.getStatusCode());
    }

    @Test
    void fullFlowReturnsInsufficientThenScoredTrend() {
        when(ml.score(anyList())).thenReturn(new MlScore(0.88, "TREND_SHIFT", 6, "lstm-v1"));
        String token = registerAndGetToken();

        for (int i = 0; i < 3; i++) postSession(token, 800 + i * 20);
        ResponseEntity<Map> early = rest.exchange("/api/trend", HttpMethod.GET, new HttpEntity<>(bearer(token)), Map.class);
        assertEquals("INSUFFICIENT_DATA", early.getBody().get("status"));

        for (int i = 3; i < 8; i++) postSession(token, 800 + i * 20);
        ResponseEntity<Map> scored = rest.exchange("/api/trend", HttpMethod.GET, new HttpEntity<>(bearer(token)), Map.class);
        assertEquals("TREND_SHIFT", scored.getBody().get("status"));
        assertNotNull(scored.getBody().get("message"));

        ResponseEntity<List> list = rest.exchange("/api/sessions", HttpMethod.GET, new HttpEntity<>(bearer(token)), List.class);
        assertEquals(8, list.getBody().size());
    }

    @Test
    void usersOnlySeeTheirOwnSessions() {
        String alice = registerAndGetToken();
        String bob = registerAndGetToken();
        postSession(alice, 900);
        ResponseEntity<List> bobs = rest.exchange("/api/sessions", HttpMethod.GET, new HttpEntity<>(bearer(bob)), List.class);
        assertEquals(0, bobs.getBody().size());
    }
}
