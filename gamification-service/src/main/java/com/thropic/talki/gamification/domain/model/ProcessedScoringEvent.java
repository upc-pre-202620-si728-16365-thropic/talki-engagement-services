package com.thropic.talki.gamification.domain.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Evaluación de una sesión ya aplicada a la racha y al XP. La restricción única sobre
 * session_id impide aplicar dos veces el mismo scoring.completed (mismo patrón que
 * progress_contributions en progress-service).
 */
@Entity
@Table(name = "gamification_processed_sessions")
public class ProcessedScoringEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false, unique = true)
    private String sessionId;

    @Column(name = "event_id")
    private String eventId;

    @Column(name = "user_id", nullable = false)
    private String userId;

    @Column(name = "overall_score", nullable = false)
    private int overallScore;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;

    protected ProcessedScoringEvent() {}

    public ProcessedScoringEvent(String sessionId, String eventId, String userId, int overallScore) {
        this.sessionId = sessionId;
        this.eventId = eventId;
        this.userId = userId;
        this.overallScore = overallScore;
        this.processedAt = Instant.now();
    }

    public String getSessionId() { return sessionId; }
    public String getEventId() { return eventId; }
    public String getUserId() { return userId; }
}
