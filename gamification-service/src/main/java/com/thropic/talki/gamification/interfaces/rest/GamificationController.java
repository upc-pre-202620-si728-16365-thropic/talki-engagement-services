package com.thropic.talki.gamification.interfaces.rest;

import com.thropic.talki.gamification.domain.model.UserStreak;
import com.thropic.talki.gamification.infrastructure.persistence.UserStreakRepository;
import com.thropic.talki.gamification.infrastructure.i18n.ApiMessages;
import com.thropic.talki.gamification.infrastructure.security.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/v1/gamification")
public class GamificationController {

    private final UserStreakRepository streakRepository;

    public GamificationController(UserStreakRepository streakRepository) {
        this.streakRepository = streakRepository;
    }

    /** SB2-04: racha del estudiante del JWT, sin que el cliente declare quién es. */
    @GetMapping("/streaks/me")
    public ResponseEntity<Map<String, Object>> getMyStreaks(
            @RequestAttribute(JwtAuthenticationFilter.USER_ID_ATTRIBUTE) String authenticatedUserId) {
        return ResponseEntity.ok(streakOf(authenticatedUserId));
    }

    /** Se conserva por compatibilidad; solo responde la racha propia. */
    @GetMapping("/streaks/{userId}")
    public ResponseEntity<Map<String, Object>> getStreaks(
            @PathVariable String userId,
            @RequestAttribute(JwtAuthenticationFilter.USER_ID_ATTRIBUTE) String authenticatedUserId,
            HttpServletRequest request) {
        if (!userId.equals(authenticatedUserId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                    "code", "FORBIDDEN",
                    "message", ApiMessages.localized(request,
                            "You can only view your own streak", "Solo puedes consultar tu propia racha"),
                    "timestamp", Instant.now().toString()));
        }
        return ResponseEntity.ok(streakOf(userId));
    }

    private Map<String, Object> streakOf(String userId) {
        UserStreak streak = streakRepository.findByUserId(userId)
                .orElse(new UserStreak(userId));

        return Map.of(
                "userId", userId,
                "currentStreak", streak.getCurrentStreak(),
                "longestStreak", streak.getLongestStreak(),
                "totalXp", streak.getTotalXp()
        );
    }

    @GetMapping("/leaderboard")
    public ResponseEntity<List<Map<String, Object>>> getLeaderboard() {
        List<Map<String, Object>> leaderboard = streakRepository.findTop10ByOrderByTotalXpDesc()
                .stream()
                .map(s -> Map.<String, Object>of(
                        "userId", s.getUserId(),
                        "totalXp", s.getTotalXp(),
                        "currentStreak", s.getCurrentStreak()
                ))
                .collect(Collectors.toList());

        return ResponseEntity.ok(leaderboard);
    }
}
