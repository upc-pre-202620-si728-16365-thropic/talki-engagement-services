package com.thropic.talki.gamification.infrastructure.messaging.consumer;

import com.thropic.talki.gamification.application.StreakProjectionService;
import com.thropic.talki.gamification.application.StreakProjectionService.StreakUpdate;
import com.thropic.talki.gamification.domain.event.AchievementUnlockedEvent;
import com.thropic.talki.gamification.domain.event.ScoringCompletedEvent;
import com.thropic.talki.gamification.domain.model.UserStreak;
import com.thropic.talki.gamification.infrastructure.messaging.config.RabbitMQConfig;
import com.thropic.talki.gamification.infrastructure.messaging.producer.AchievementUnlockedPublisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Optional;

@Component
public class ScoringCompletedConsumer {

    private static final Logger log = LoggerFactory.getLogger(ScoringCompletedConsumer.class);

    private final StreakProjectionService projectionService;
    private final AchievementUnlockedPublisher publisher;
    private final Clock clock;

    public ScoringCompletedConsumer(StreakProjectionService projectionService,
                                    AchievementUnlockedPublisher publisher,
                                    Clock clock) {
        this.projectionService = projectionService;
        this.publisher = publisher;
        this.clock = clock;
    }

    @RabbitListener(queues = RabbitMQConfig.QUEUE_IN)
    public void onScoringCompleted(ScoringCompletedEvent event) {
        if (isBlank(event.getSessionId()) || isBlank(event.getUserId())) {
            // Sin sessionId no se puede garantizar una sola aplicación: a la cola de fallos.
            throw new AmqpRejectAndDontRequeueException(
                    "scoring.completed sin sessionId/userId, eventId=" + event.getEventId());
        }
        if (!UserStreak.isValidScore(event.getOverallScore())) {
            log.warn("[gamification-service] scoring.completed con puntaje inválido ignorado — "
                    + "sessionId={} score={}", event.getSessionId(), event.getOverallScore());
            return;
        }
        log.info("[gamification-service] Procesando score — userId={} sessionId={} score={}",
                event.getUserId(), event.getSessionId(), event.getOverallScore());

        LocalDate sessionDate = LocalDate.now(clock);
        Optional<StreakUpdate> updated;
        try {
            updated = projectionService.apply(event, sessionDate);
        } catch (DataIntegrityViolationException race) {
            // Otra entrega aplicó esta sesión a la vez. Si la violación fue por otra
            // causa (p. ej. la primera racha del usuario creada en paralelo), se reintenta.
            if (!projectionService.alreadyApplied(event.getSessionId())) {
                throw race;
            }
            updated = Optional.empty();
        }

        updated.ifPresentOrElse(
                update -> checkAndPublishAchievements(update, event),
                () -> log.warn("[gamification-service] scoring.completed duplicado ignorado — sessionId={}",
                        event.getSessionId()));
    }

    private void checkAndPublishAchievements(StreakUpdate update, ScoringCompletedEvent event) {
        UserStreak streak = update.streak();
        // Solo el día en que la racha llega a 7, no en cada sesión extra de ese día.
        if (update.reached(7)) {
            publisher.publish(new AchievementUnlockedEvent(
                    event.getUserId(), "streak_7",
                    "Racha de 7 días", "Practicaste 7 días consecutivos"
            ));
        }
        if (streak.getTotalXp() >= 1000 && streak.getTotalXp() - event.getOverallScore() < 1000) {
            publisher.publish(new AchievementUnlockedEvent(
                    event.getUserId(), "xp_1000",
                    "1000 XP", "Alcanzaste 1000 puntos de experiencia"
            ));
        }
        if (event.getOverallScore() == 100) {
            publisher.publish(new AchievementUnlockedEvent(
                    event.getUserId(), "perfect_score",
                    "Puntuación perfecta", "Obtuviste 100/100 en una sesión"
            ));
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
