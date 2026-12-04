package com.thropic.talki.gamification.domain.model;

import jakarta.persistence.*;

import java.time.LocalDate;

@Entity
@Table(name = "user_streaks")
public class UserStreak {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String userId;

    private int currentStreak;
    private int longestStreak;
    private int totalXp;
    private LocalDate lastSessionDate;

    public UserStreak() {}

    public UserStreak(String userId) {
        this.userId = userId;
    }

    /** Puntaje mínimo y máximo de una evaluación válida (scoring-service publica 0..100). */
    public static final int MIN_VALID_SCORE = 1;
    public static final int MAX_VALID_SCORE = 100;

    /**
     * Un puntaje 0 o fuera de rango no corresponde a una sesión evaluada: no cuenta
     * para la racha ni suma XP.
     */
    public static boolean isValidScore(int score) {
        return score >= MIN_VALID_SCORE && score <= MAX_VALID_SCORE;
    }

    /**
     * Registra una sesión evaluada en el día {@code sessionDate} (hora de Lima).
     *
     * <ul>
     *   <li>primer día o tras un hueco de uno o más días: la racha vuelve a 1;</li>
     *   <li>día siguiente al último: la racha sube en 1;</li>
     *   <li>mismo día (o un día anterior, por un evento atrasado): la racha no cambia.</li>
     * </ul>
     * La racha sube como máximo una vez por día. El XP suma en cada sesión válida.
     *
     * @return {@code false} si el puntaje no es válido y la sesión se ignoró
     */
    public boolean recordSession(int score, LocalDate sessionDate) {
        if (sessionDate == null) {
            throw new IllegalArgumentException("sessionDate es obligatorio");
        }
        if (!isValidScore(score)) {
            return false;
        }
        if (lastSessionDate == null || sessionDate.isAfter(lastSessionDate)) {
            if (lastSessionDate != null && lastSessionDate.plusDays(1).equals(sessionDate)) {
                currentStreak++;
            } else {
                currentStreak = 1;
            }
            lastSessionDate = sessionDate;
        }
        if (currentStreak > longestStreak) longestStreak = currentStreak;
        totalXp += score;
        return true;
    }

    public Long getId() { return id; }
    public String getUserId() { return userId; }
    public void setUserId(String u) { this.userId = u; }
    public int getCurrentStreak() { return currentStreak; }
    public void setCurrentStreak(int c) { this.currentStreak = c; }
    public int getLongestStreak() { return longestStreak; }
    public void setLongestStreak(int l) { this.longestStreak = l; }
    public int getTotalXp() { return totalXp; }
    public void setTotalXp(int t) { this.totalXp = t; }
    public LocalDate getLastSessionDate() { return lastSessionDate; }
    public void setLastSessionDate(LocalDate d) { this.lastSessionDate = d; }
}
