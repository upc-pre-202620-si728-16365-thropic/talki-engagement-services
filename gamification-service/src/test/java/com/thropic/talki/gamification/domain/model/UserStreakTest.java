package com.thropic.talki.gamification.domain.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** SB2-05-A: la racha sube como máximo una vez por día con una sesión válida. */
class UserStreakTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 4);

    private UserStreak streak;

    @BeforeEach
    void setUp() {
        streak = new UserStreak("user-manuel-001");
    }

    @Test
    void recordSession_whenFirstSession_shouldStartStreakAtOne() {
        assertThat(streak.recordSession(75, DAY)).isTrue();

        assertThat(streak.getCurrentStreak()).isEqualTo(1);
        assertThat(streak.getLongestStreak()).isEqualTo(1);
        assertThat(streak.getTotalXp()).isEqualTo(75);
        assertThat(streak.getLastSessionDate()).isEqualTo(DAY);
    }

    @Test
    void recordSession_whenConsecutiveDays_shouldIncrementStreak() {
        streak.setLastSessionDate(DAY.minusDays(1));
        streak.setCurrentStreak(3);
        streak.setLongestStreak(3);

        streak.recordSession(80, DAY);

        assertThat(streak.getCurrentStreak()).isEqualTo(4);
        assertThat(streak.getLongestStreak()).isEqualTo(4);
    }

    @Test
    void recordSession_onThreeConsecutiveDays_shouldReachThree() {
        streak.recordSession(70, DAY);
        streak.recordSession(70, DAY.plusDays(1));
        streak.recordSession(70, DAY.plusDays(2));

        assertThat(streak.getCurrentStreak()).isEqualTo(3);
        assertThat(streak.getLastSessionDate()).isEqualTo(DAY.plusDays(2));
    }

    @Test
    void recordSession_whenSessionOnSameDay_shouldKeepCurrentStreak() {
        streak.setLastSessionDate(DAY);
        streak.setCurrentStreak(5);
        streak.setLongestStreak(5);

        streak.recordSession(90, DAY);

        assertThat(streak.getCurrentStreak()).isEqualTo(5);
    }

    @Test
    void recordSession_manyTimesTheSameDay_shouldIncreaseStreakOnlyOnce() {
        streak.recordSession(60, DAY);
        streak.recordSession(70, DAY.plusDays(1));
        streak.recordSession(80, DAY.plusDays(1));
        streak.recordSession(90, DAY.plusDays(1));

        assertThat(streak.getCurrentStreak()).isEqualTo(2);
        assertThat(streak.getTotalXp()).as("el XP sí suma en cada sesión válida").isEqualTo(300);
    }

    @Test
    void recordSession_whenGapInDays_shouldResetStreakToOne() {
        streak.setLastSessionDate(DAY.minusDays(3));
        streak.setCurrentStreak(10);
        streak.setLongestStreak(10);

        streak.recordSession(60, DAY);

        assertThat(streak.getCurrentStreak()).isEqualTo(1);
        assertThat(streak.getLongestStreak()).isEqualTo(10);
    }

    @Test
    void recordSession_whenSkippingExactlyOneDay_shouldResetStreakToOne() {
        streak.recordSession(60, DAY);
        streak.recordSession(60, DAY.plusDays(2));

        assertThat(streak.getCurrentStreak()).isEqualTo(1);
    }

    @Test
    void recordSession_withALateEventFromAnEarlierDay_shouldNotMoveTheStreakBack() {
        streak.setLastSessionDate(DAY);
        streak.setCurrentStreak(4);
        streak.setLongestStreak(4);

        streak.recordSession(60, DAY.minusDays(1));

        assertThat(streak.getCurrentStreak()).isEqualTo(4);
        assertThat(streak.getLastSessionDate()).isEqualTo(DAY);
    }

    @Test
    void recordSession_withZeroOrOutOfRangeScore_shouldBeIgnored() {
        assertThat(streak.recordSession(0, DAY)).isFalse();
        assertThat(streak.recordSession(-5, DAY)).isFalse();
        assertThat(streak.recordSession(101, DAY)).isFalse();

        assertThat(streak.getCurrentStreak()).isZero();
        assertThat(streak.getTotalXp()).isZero();
        assertThat(streak.getLastSessionDate()).isNull();
    }

    @Test
    void recordSession_withoutDate_shouldFail() {
        assertThatThrownBy(() -> streak.recordSession(80, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void recordSession_xpAccumulatesAcrossSessions() {
        streak.recordSession(80, DAY);
        streak.recordSession(70, DAY);
        streak.recordSession(90, DAY);

        assertThat(streak.getTotalXp()).isEqualTo(240);
    }

    @Test
    void recordSession_whenCurrentStreakExceedsLongest_shouldUpdateLongest() {
        streak.setLastSessionDate(DAY.minusDays(1));
        streak.setCurrentStreak(7);
        streak.setLongestStreak(7);

        streak.recordSession(85, DAY);

        assertThat(streak.getLongestStreak()).isEqualTo(8);
    }
}
