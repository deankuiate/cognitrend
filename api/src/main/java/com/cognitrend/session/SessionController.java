package com.cognitrend.session;

import com.cognitrend.session.SessionDtos.SessionRequest;
import com.cognitrend.session.SessionDtos.SessionResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/sessions")
public class SessionController {

    private final GameSessionRepository sessions;

    public SessionController(GameSessionRepository sessions) {
        this.sessions = sessions;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SessionResponse record(@AuthenticationPrincipal String userId, @Valid @RequestBody SessionRequest r) {
        GameSession saved = sessions.save(new GameSession(
                UUID.fromString(userId), r.gameType(), r.reactionMs(), r.accuracy(),
                r.completionSec(), r.rtStd(), r.playedAt() != null ? r.playedAt() : Instant.now()));
        return SessionResponse.from(saved);
    }

    @GetMapping
    public List<SessionResponse> list(@AuthenticationPrincipal String userId,
                                      @RequestParam(defaultValue = "50") int limit) {
        int size = Math.max(1, Math.min(limit, 200));
        return sessions.findByUserIdOrderByPlayedAtDesc(UUID.fromString(userId), PageRequest.of(0, size))
                .stream().map(SessionResponse::from).toList();
    }
}
