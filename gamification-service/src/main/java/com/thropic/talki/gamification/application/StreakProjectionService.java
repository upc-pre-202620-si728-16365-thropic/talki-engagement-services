package com.thropic.talki.gamification.application;

import com.thropic.talki.gamification.domain.event.ScoringCompletedEvent;
import com.thropic.talki.gamification.domain.model.ProcessedScoringEvent;
import com.thropic.talki.gamification.domain.model.UserStreak;
import com.thropic.talki.gamification.infrastructure.persistence.ProcessedScoringEventRepository;
import com.thropic.talki.gamification.infrastructure.persistence.UserStreakRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Optional;

/** Aplica una evaluación a la racha y al XP del propietario, una sola vez por sesión. */
@Service
public class StreakProjectionService {

    private final UserStreakRepository streakRepository;
    private final ProcessedScoringEventRepository processedRepository;

    public StreakProjectionService(UserStreakRepository streakRepository,
                                   ProcessedScoringEventRepository processedRepository) {
        this.streakRepository = streakRepository;
        this.processedRepository = processedRepository;
    }

    /**
     * El registro de la sesión procesada y la racha se confirman juntos: o se aplican
     * ambos o ninguno.
     *
     * @return la racha actualizada con la racha previa, o vacío si la sesión ya estaba aplicada
     */
    @Transactional
    public Optional<StreakUpdate> apply(ScoringCompletedEvent event, LocalDate sessionDate) {
        if (processedRepository.existsBySessionId(event.getSessionId())) {
            return Optional.empty();
        }
        processedRepository.save(new ProcessedScoringEvent(
                event.getSessionId(), event.getEventId(), event.getUserId(), event.getOverallScore()));
        UserStreak streak = streakRepository.findByUserId(event.getUserId())
                .orElseGet(() -> new UserStreak(event.getUserId()));
        int previousStreak = streak.getCurrentStreak();
        streak.recordSession(event.getOverallScore(), sessionDate);
        return Optional.of(new StreakUpdate(streakRepository.save(streak), previousStreak));
    }

    /** Racha tras aplicar la sesión y la que tenía antes, para detectar logros recién alcanzados. */
    public record StreakUpdate(UserStreak streak, int previousStreak) {
        public boolean reached(int days) {
            return previousStreak < days && streak.getCurrentStreak() == days;
        }
    }

    @Transactional(readOnly = true)
    public boolean alreadyApplied(String sessionId) {
        return processedRepository.existsBySessionId(sessionId);
    }
}
