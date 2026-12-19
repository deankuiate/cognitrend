package com.cognitrend.session;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "game_sessions")
public class GameSession implements Persistable<UUID> {
    @Id
    private UUID id = UUID.randomUUID();
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Column(name = "game_type", nullable = false)
    private String gameType;
    @Column(name = "reaction_ms", nullable = false)
    private double reactionMs;
    @Column(nullable = false)
    private double accuracy;
    @Column(name = "completion_sec", nullable = false)
    private double completionSec;
    @Column(name = "rt_std", nullable = false)
    private double rtStd;
    @Column(name = "played_at", nullable = false)
    private Instant playedAt;

    // We assign the UUID ourselves, so tell Spring Data when the row is new;
    // otherwise save() does a needless SELECT before every INSERT.
    @Transient
    private boolean isNew = true;

    @Override
    public boolean isNew() { return isNew; }

    @PostLoad
    @PostPersist
    void markNotNew() { isNew = false; }

    protected GameSession() {}

    public GameSession(UUID userId, String gameType, double reactionMs, double accuracy,
                       double completionSec, double rtStd, Instant playedAt) {
        this.userId = userId;
        this.gameType = gameType;
        this.reactionMs = reactionMs;
        this.accuracy = accuracy;
        this.completionSec = completionSec;
        this.rtStd = rtStd;
        this.playedAt = playedAt;
    }

    @Override
    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getGameType() { return gameType; }
    public double getReactionMs() { return reactionMs; }
    public double getAccuracy() { return accuracy; }
    public double getCompletionSec() { return completionSec; }
    public double getRtStd() { return rtStd; }
    public Instant getPlayedAt() { return playedAt; }
}
