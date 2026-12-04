package com.thropic.talki.gamification.application;

import com.thropic.talki.gamification.application.StreakProjectionService.StreakUpdate;
import com.thropic.talki.gamification.domain.event.ScoringCompletedEvent;
import com.thropic.talki.gamification.domain.model.ProcessedScoringEvent;
import com.thropic.talki.gamification.domain.model.UserStreak;
import com.thropic.talki.gamification.infrastructure.persistence.ProcessedScoringEventRepository;
import com.thropic.talki.gamification.infrastructure.persistence.UserStreakRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** SB2-05-B: la misma sesión no suma racha ni XP dos veces. */
@ExtendWith(MockitoExtension.class)
class StreakProjectionServiceTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 4);

    @Mock
    private UserStreakRepository streakRepository;

    @Mock
    private ProcessedScoringEventRepository processedRepository;

    @InjectMocks
    private StreakProjectionService service;

    private ScoringCompletedEvent event(String sessionId, int score) {
        ScoringCompletedEvent event = new ScoringCompletedEvent();
        event.setEventId("evt-" + sessionId);
        event.setSessionId(sessionId);
        event.setUserId("user-1");
        event.setOverallScore(score);
        return event;
    }

    @Test
    void apply_whenSessionIsNew_shouldRecordItAndUpdateTheStreak() {
        when(processedRepository.existsBySessionId("s-1")).thenReturn(false);
        when(streakRepository.findByUserId("user-1")).thenReturn(Optional.empty());
        when(streakRepository.save(any(UserStreak.class))).thenAnswer(inv -> inv.getArgument(0));

        Optional<StreakUpdate> update = service.apply(event("s-1", 80), DAY);

        assertThat(update).isPresent();
        assertThat(update.get().previousStreak()).isZero();
        assertThat(update.get().streak().getCurrentStreak()).isEqualTo(1);
        assertThat(update.get().streak().getTotalXp()).isEqualTo(80);
        ArgumentCaptor<ProcessedScoringEvent> captor = ArgumentCaptor.forClass(ProcessedScoringEvent.class);
        verify(processedRepository).save(captor.capture());
        assertThat(captor.getValue().getSessionId()).isEqualTo("s-1");
        assertThat(captor.getValue().getEventId()).isEqualTo("evt-s-1");
    }

    @Test
    void apply_whenSessionWasAlreadyApplied_shouldChangeNothing() {
        when(processedRepository.existsBySessionId("s-1")).thenReturn(true);

        Optional<StreakUpdate> update = service.apply(event("s-1", 80), DAY);

        assertThat(update).isEmpty();
        verify(streakRepository, never()).save(any());
        verify(processedRepository, never()).save(any());
    }

    @Test
    void apply_duplicateEvent_shouldNotIncrementStreakOrXpTwice() {
        UserStreak streak = new UserStreak("user-1");
        streak.setLastSessionDate(DAY.minusDays(1));
        streak.setCurrentStreak(2);
        streak.setLongestStreak(2);
        streak.setTotalXp(100);
        when(streakRepository.findByUserId("user-1")).thenReturn(Optional.of(streak));
        when(streakRepository.save(any(UserStreak.class))).thenAnswer(inv -> inv.getArgument(0));
        when(processedRepository.existsBySessionId("s-dup")).thenReturn(false, true);

        service.apply(event("s-dup", 50), DAY);
        Optional<StreakUpdate> second = service.apply(event("s-dup", 50), DAY.plusDays(1));

        assertThat(second).isEmpty();
        assertThat(streak.getCurrentStreak()).isEqualTo(3);
        assertThat(streak.getTotalXp()).isEqualTo(150);
    }

    @Test
    void streakUpdate_reached_shouldBeTrueOnlyWhenCrossingTheThreshold() {
        UserStreak seven = new UserStreak("user-1");
        seven.setCurrentStreak(7);

        assertThat(new StreakUpdate(seven, 6).reached(7)).isTrue();
        assertThat(new StreakUpdate(seven, 7).reached(7)).as("segunda sesión del día 7").isFalse();
    }
}
