package com.cognitrend.session;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface GameSessionRepository extends JpaRepository<GameSession, UUID> {
    List<GameSession> findByUserIdOrderByPlayedAtDesc(UUID userId, Pageable pageable);
}
