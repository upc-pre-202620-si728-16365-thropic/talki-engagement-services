package com.thropic.talki.gamification.contract;

import com.thropic.talki.gamification.domain.model.UserStreak;
import com.thropic.talki.gamification.infrastructure.persistence.ProcessedScoringEventRepository;
import com.thropic.talki.gamification.infrastructure.persistence.UserStreakRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.IOException;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/**
 * SB2-05-A/B con RabbitMQ real y el payload real de scoring-service: la racha deja de
 * quedarse en 0 y la misma sesión entregada dos veces suma una sola vez.
 */
@SpringBootTest
class StreakProjectionIT extends AbstractRabbitIT {

    @Autowired
    private UserStreakRepository streakRepository;

    @Autowired
    private ProcessedScoringEventRepository processedRepository;

    @Test
    void realScoringCompletedEvent_shouldStartTheStreak() throws IOException {
        String userId = "user-" + UUID.randomUUID();

        publishScoringCompleted(UUID.randomUUID().toString(), "session-" + UUID.randomUUID(), userId, 87);

        await().atMost(Duration.ofSeconds(15)).until(() -> streakRepository.findByUserId(userId).isPresent());
        UserStreak streak = streakRepository.findByUserId(userId).orElseThrow();
        assertThat(streak.getCurrentStreak()).isEqualTo(1);
        assertThat(streak.getTotalXp()).isEqualTo(87);
    }

    @Test
    void sameSessionDeliveredTwice_shouldCountOnce() throws IOException {
        String userId = "user-" + UUID.randomUUID();
        String sessionId = "session-" + UUID.randomUUID();
        String eventId = UUID.randomUUID().toString();
        String laterSession = "session-" + UUID.randomUUID();

        publishScoringCompleted(eventId, sessionId, userId, 80);
        publishScoringCompleted(eventId, sessionId, userId, 80);
        // Otra sesión después del duplicado: cuando se aplica, el duplicado ya se consumió.
        publishScoringCompleted(UUID.randomUUID().toString(), laterSession, userId, 20);

        await().atMost(Duration.ofSeconds(15)).until(() -> processedRepository.existsBySessionId(laterSession));
        UserStreak streak = streakRepository.findByUserId(userId).orElseThrow();
        assertThat(streak.getTotalXp()).as("el evento repetido no suma XP otra vez").isEqualTo(100);
        assertThat(streak.getCurrentStreak()).as("mismo día: la racha sigue en 1").isEqualTo(1);
    }

    @Test
    void zeroScore_shouldNotStartAStreak() throws IOException {
        String userId = "user-" + UUID.randomUUID();
        String validSession = "session-" + UUID.randomUUID();

        publishScoringCompleted(UUID.randomUUID().toString(), "session-" + UUID.randomUUID(), userId, 0);
        publishScoringCompleted(UUID.randomUUID().toString(), validSession, userId, 50);

        await().atMost(Duration.ofSeconds(15)).until(() -> processedRepository.existsBySessionId(validSession));
        UserStreak streak = streakRepository.findByUserId(userId).orElseThrow();
        assertThat(streak.getTotalXp()).isEqualTo(50);
        assertThat(streak.getCurrentStreak()).isEqualTo(1);
    }
}
