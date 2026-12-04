package com.thropic.talki.gamification.infrastructure.persistence;

import com.thropic.talki.gamification.domain.model.ProcessedScoringEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProcessedScoringEventRepository extends JpaRepository<ProcessedScoringEvent, Long> {
    boolean existsBySessionId(String sessionId);
}
