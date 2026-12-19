package com.cognitrend.trend;

import com.cognitrend.session.GameSession;
import com.cognitrend.session.GameSessionRepository;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
public class TrendService {

    static final int MIN_SESSIONS = 6;   // mirrors the ML service: never score on thin data
    static final int HISTORY = 40;

    private final GameSessionRepository sessions;
    private final MlClient ml;
    // Key includes the latest session id, so a new session naturally invalidates the entry.
    private final Cache<String, TrendResponse> cache = Caffeine.newBuilder()
            .maximumSize(10_000).expireAfterWrite(Duration.ofMinutes(10)).build();

    public TrendService(GameSessionRepository sessions, MlClient ml) {
        this.sessions = sessions;
        this.ml = ml;
    }

    public TrendResponse trendFor(UUID userId) {
        List<GameSession> recent = new ArrayList<>(
                sessions.findByUserIdOrderByPlayedAtDesc(userId, PageRequest.of(0, HISTORY)));
        if (recent.size() < MIN_SESSIONS) {
            return new TrendResponse("INSUFFICIENT_DATA", null, recent.size(), null,
                    "Play at least " + MIN_SESSIONS + " sessions to see a trend. " + TrendResponse.DISCLAIMER);
        }
        String key = userId + ":" + recent.get(0).getId();
        TrendResponse cached = cache.getIfPresent(key);
        if (cached != null) {
            return cached;
        }
        Collections.reverse(recent);  // oldest -> newest, the order the model expects
        MlScore score = ml.score(recent.stream().map(s ->
                new SessionPoint(s.getReactionMs(), s.getAccuracy(), s.getCompletionSec(), s.getRtStd())).toList());
        TrendResponse result = new TrendResponse(score.status(), score.trendScore(), score.sessionsUsed(),
                score.modelVersion(), TrendResponse.DISCLAIMER);
        cache.put(key, result);
        return result;
    }
}
