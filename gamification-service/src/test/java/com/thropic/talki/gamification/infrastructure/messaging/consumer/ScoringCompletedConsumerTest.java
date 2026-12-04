package com.thropic.talki.gamification.infrastructure.messaging.consumer;

import com.thropic.talki.gamification.application.StreakProjectionService;
import com.thropic.talki.gamification.application.StreakProjectionService.StreakUpdate;
import com.thropic.talki.gamification.domain.event.AchievementUnlockedEvent;
import com.thropic.talki.gamification.domain.event.ScoringCompletedEvent;
import com.thropic.talki.gamification.domain.model.UserStreak;
import com.thropic.talki.gamification.infrastructure.messaging.producer.AchievementUnlockedPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ScoringCompletedConsumerTest {

    private static final ZoneId LIMA = ZoneId.of("America/Lima");

    @Mock
    private StreakProjectionService projectionService;

    @Mock
    private AchievementUnlockedPublisher publisher;

    private ScoringCompletedConsumer consumer;

    @BeforeEach
    void setUp() {
        // 2026-12-05T03:30Z son las 22:30 del 4 de diciembre en Lima.
        Clock clock = Clock.fixed(Instant.parse("2026-12-05T03:30:00Z"), LIMA);
        consumer = new ScoringCompletedConsumer(projectionService, publisher, clock);
    }

    private ScoringCompletedEvent baseEvent(String userId, int score) {
        ScoringCompletedEvent event = new ScoringCompletedEvent();
        event.setEventId("evt-" + userId);
        event.setEventType("scoring.completed");
        event.setOccurredAt(Instant.now());
        event.setSessionId("sess-" + userId);
        event.setUserId(userId);
        event.setOverallScore(score);
        return event;
    }

    private StreakUpdate update(int previousStreak, int currentStreak, int totalXp) {
        UserStreak streak = new UserStreak("user-1");
        streak.setCurrentStreak(currentStreak);
        streak.setTotalXp(totalXp);
        return new StreakUpdate(streak, previousStreak);
    }

    @Test
    void onScoringCompleted_shouldUseTheDayInLimaNotUtc() {
        when(projectionService.apply(any(), any())).thenReturn(Optional.of(update(0, 1, 80)));

        consumer.onScoringCompleted(baseEvent("user-1", 80));

        verify(projectionService).apply(any(ScoringCompletedEvent.class), eq(LocalDate.of(2026, 12, 4)));
    }

    @Test
    void onScoringCompleted_whenStreakReaches7_shouldPublishStreak7Achievement() {
        when(projectionService.apply(any(), any())).thenReturn(Optional.of(update(6, 7, 400)));

        consumer.onScoringCompleted(baseEvent("user-1", 70));

        ArgumentCaptor<AchievementUnlockedEvent> captor =
                ArgumentCaptor.forClass(AchievementUnlockedEvent.class);
        verify(publisher).publish(captor.capture());
        assertThat(captor.getValue().getAchievementId()).isEqualTo("streak_7");
    }

    @Test
    void onScoringCompleted_whenSecondSessionOnDay7_shouldNotPublishStreak7Again() {
        when(projectionService.apply(any(), any())).thenReturn(Optional.of(update(7, 7, 400)));

        consumer.onScoringCompleted(baseEvent("user-1", 70));

        verify(publisher, never()).publish(any());
    }

    @Test
    void onScoringCompleted_whenPerfectScore_shouldPublishPerfectAchievement() {
        when(projectionService.apply(any(), any())).thenReturn(Optional.of(update(0, 1, 100)));

        consumer.onScoringCompleted(baseEvent("user-1", 100));

        ArgumentCaptor<AchievementUnlockedEvent> captor =
                ArgumentCaptor.forClass(AchievementUnlockedEvent.class);
        verify(publisher).publish(captor.capture());
        assertThat(captor.getValue().getAchievementId()).isEqualTo("perfect_score");
    }

    @Test
    void onScoringCompleted_whenCrossing1000Xp_shouldPublishXp1000Achievement() {
        when(projectionService.apply(any(), any())).thenReturn(Optional.of(update(1, 1, 1030)));

        consumer.onScoringCompleted(baseEvent("user-1", 80));

        ArgumentCaptor<AchievementUnlockedEvent> captor =
                ArgumentCaptor.forClass(AchievementUnlockedEvent.class);
        verify(publisher).publish(captor.capture());
        assertThat(captor.getValue().getAchievementId()).isEqualTo("xp_1000");
    }

    @Test
    void onScoringCompleted_whenAlreadyOver1000Xp_shouldNotPublishXp1000Again() {
        when(projectionService.apply(any(), any())).thenReturn(Optional.of(update(1, 1, 1580)));

        consumer.onScoringCompleted(baseEvent("user-1", 80));

        verify(publisher, never()).publish(any());
    }

    @Test
    void onScoringCompleted_whenDuplicate_shouldNotPublishAnything() {
        when(projectionService.apply(any(), any())).thenReturn(Optional.empty());

        consumer.onScoringCompleted(baseEvent("user-1", 100));

        verify(publisher, never()).publish(any());
    }

    @Test
    void onScoringCompleted_whenConcurrentDuplicateLosesTheRace_shouldBeIgnored() {
        when(projectionService.apply(any(), any())).thenThrow(new DataIntegrityViolationException("dup"));
        when(projectionService.alreadyApplied("sess-user-1")).thenReturn(true);

        consumer.onScoringCompleted(baseEvent("user-1", 100));

        verify(publisher, never()).publish(any());
    }

    @Test
    void onScoringCompleted_whenIntegrityViolationIsNotADuplicate_shouldRethrowForRetry() {
        when(projectionService.apply(any(), any())).thenThrow(new DataIntegrityViolationException("other"));
        when(projectionService.alreadyApplied("sess-user-1")).thenReturn(false);

        assertThatThrownBy(() -> consumer.onScoringCompleted(baseEvent("user-1", 80)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void onScoringCompleted_withZeroScore_shouldSkipWithoutTouchingTheStreak() {
        consumer.onScoringCompleted(baseEvent("user-1", 0));

        verifyNoInteractions(projectionService, publisher);
    }

    @Test
    void onScoringCompleted_withoutSessionId_shouldGoToTheDeadLetterQueue() {
        ScoringCompletedEvent event = baseEvent("user-1", 80);
        event.setSessionId(null);

        assertThatThrownBy(() -> consumer.onScoringCompleted(event))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        verifyNoInteractions(projectionService);
    }

    @Test
    void onScoringCompleted_whenScoreNeitherPerfectNorStreakNor1000Xp_shouldNotPublishAnyAchievement() {
        when(projectionService.apply(any(), any())).thenReturn(Optional.of(update(0, 1, 65)));

        consumer.onScoringCompleted(baseEvent("user-1", 65));

        verify(publisher, never()).publish(any());
    }
}
