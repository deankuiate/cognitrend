package com.cognitrend;

import com.cognitrend.session.GameSession;
import com.cognitrend.session.GameSessionRepository;
import com.cognitrend.trend.MlClient;
import com.cognitrend.trend.MlScore;
import com.cognitrend.trend.SessionPoint;
import com.cognitrend.trend.TrendResponse;
import com.cognitrend.trend.TrendService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TrendServiceTest {

    private GameSessionRepository repo;
    private MlClient ml;
    private TrendService service;
    private final UUID userId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        repo = mock(GameSessionRepository.class);
        ml = mock(MlClient.class);
        service = new TrendService(repo, ml);
    }

    /** Newest first, like the repository returns them; reaction time grows with each later session. */
    private List<GameSession> sessions(int n) {
        List<GameSession> list = new ArrayList<>();
        Instant now = Instant.now();
        for (int i = n - 1; i >= 0; i--) {
            list.add(new GameSession(userId, "memory", 800 + i * 10, 0.9, 60, 150, now.minus(n - i, ChronoUnit.DAYS)));
        }
        return list;
    }

    @Test
    void tooFewSessionsNeverCallsMl() {
        when(repo.findByUserIdOrderByPlayedAtDesc(any(), any())).thenReturn(sessions(5));
        TrendResponse r = service.trendFor(userId);
        assertEquals("INSUFFICIENT_DATA", r.status());
        assertNull(r.trendScore());
        verify(ml, never()).score(anyList());
    }

    @Test
    void sendsSessionsOldestFirstAndMapsResult() {
        when(repo.findByUserIdOrderByPlayedAtDesc(any(), any())).thenReturn(sessions(8));
        when(ml.score(anyList())).thenReturn(new MlScore(0.91, "TREND_SHIFT", 8, "lstm-v1"));

        TrendResponse r = service.trendFor(userId);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<SessionPoint>> captor = ArgumentCaptor.forClass(List.class);
        verify(ml).score(captor.capture());
        List<SessionPoint> sent = captor.getValue();
        assertEquals(8, sent.size());
        assertEquals(800.0, sent.get(0).reactionMs());   // oldest first
        assertEquals(870.0, sent.get(7).reactionMs());
        assertEquals("TREND_SHIFT", r.status());
        assertEquals(0.91, r.trendScore());
    }

    @Test
    void repeatedCallWithNoNewSessionHitsCache() {
        when(repo.findByUserIdOrderByPlayedAtDesc(any(), any())).thenReturn(sessions(8));
        when(ml.score(anyList())).thenReturn(new MlScore(0.2, "STABLE", 8, "lstm-v1"));
        service.trendFor(userId);
        service.trendFor(userId);
        verify(ml, times(1)).score(anyList());
    }
}
