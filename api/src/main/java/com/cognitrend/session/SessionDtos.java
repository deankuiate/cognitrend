package com.cognitrend.session;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class SessionDtos {
    private SessionDtos() {}

    public record SessionRequest(
            @NotBlank @Size(max = 40) String gameType,
            @NotNull @DecimalMin(value = "0.0", inclusive = false) @DecimalMax("20000") Double reactionMs,
            @NotNull @DecimalMin("0.0") @DecimalMax("1.0") Double accuracy,
            @NotNull @DecimalMin(value = "0.0", inclusive = false) @DecimalMax("3600") Double completionSec,
            @NotNull @DecimalMin("0.0") @DecimalMax("20000") Double rtStd,
            @PastOrPresent Instant playedAt) {}

    public record SessionResponse(UUID id, String gameType, double reactionMs, double accuracy,
                                  double completionSec, double rtStd, Instant playedAt) {
        static SessionResponse from(GameSession s) {
            return new SessionResponse(s.getId(), s.getGameType(), s.getReactionMs(), s.getAccuracy(),
                    s.getCompletionSec(), s.getRtStd(), s.getPlayedAt());
        }
    }
}
