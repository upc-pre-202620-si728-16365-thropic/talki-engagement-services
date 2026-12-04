package com.thropic.talki.gamification.interfaces.rest;

import com.thropic.talki.gamification.domain.model.UserStreak;
import com.thropic.talki.gamification.infrastructure.persistence.UserStreakRepository;
import com.thropic.talki.gamification.infrastructure.security.JwtAuthenticationFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.net.URI;
import java.util.List;
import java.util.Optional;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** SB2-04: la racha se consulta con la identidad del JWT, nunca con la que declara el cliente. */
@WebMvcTest(GamificationController.class)
@Import(JwtAuthenticationFilter.class)
@TestPropertySource(properties = "jwt.secret=" + TestTokens.SECRET)
class GamificationControllerSecurityTest {

    @Autowired
    private MockMvc mvc;

    @MockBean
    private UserStreakRepository streakRepository;

    @BeforeEach
    void ownerHasAStreak() {
        UserStreak streak = new UserStreak("42");
        when(streakRepository.findByUserId(anyString())).thenReturn(Optional.empty());
        when(streakRepository.findByUserId("42")).thenReturn(Optional.of(streak));
        when(streakRepository.findTop10ByOrderByTotalXpDesc()).thenReturn(List.of(streak));
    }

    @Test
    void myStreaks_shouldUseTheTokenUser() throws Exception {
        mvc.perform(get("/v1/gamification/streaks/me")
                        .header("Authorization", "Bearer " + TestTokens.forUser("42")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("42"));
    }

    @Test
    void streaksOfTheSameUser_shouldStillWork() throws Exception {
        mvc.perform(get("/v1/gamification/streaks/42")
                        .header("Authorization", "Bearer " + TestTokens.forUser("42")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("42"));
    }

    @Test
    void streaksOfAnotherUser_shouldAnswer403() throws Exception {
        mvc.perform(get("/v1/gamification/streaks/42")
                        .header("Authorization", "Bearer " + TestTokens.forUser("7")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("You can only view your own streak"))
                .andExpect(jsonPath("$.currentStreak").doesNotExist());
    }

    /** SB2-03-A: mismo code, mensaje en español si el cliente lo pide. */
    @Test
    void streaksOfAnotherUser_withSpanishAcceptLanguage_shouldAnswer403InSpanish() throws Exception {
        mvc.perform(get("/v1/gamification/streaks/42")
                        .header("Accept-Language", "es-PE")
                        .header("Authorization", "Bearer " + TestTokens.forUser("7")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("Solo puedes consultar tu propia racha"));
    }

    @Test
    void withoutToken_shouldAnswer401InEnglishByDefaultAndInSpanishOnRequest() throws Exception {
        mvc.perform(get("/v1/gamification/streaks/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("A valid token is required"));
        mvc.perform(get("/v1/gamification/streaks/me").header("Accept-Language", "es"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"))
                .andExpect(jsonPath("$.message").value("Se requiere un token válido"));
    }

    @Test
    void withoutValidToken_shouldAnswer401() throws Exception {
        mvc.perform(get("/v1/gamification/streaks/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        mvc.perform(get("/v1/gamification/streaks/me")
                        .header("Authorization", "Bearer " + TestTokens.expiredForUser("42")))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/v1/gamification/leaderboard")
                        .header("Authorization", "Bearer " + TestTokens.signedWithOtherSecret("42")))
                .andExpect(status().isUnauthorized());
    }

    /** Hallazgo de Codex en el PR #5: una ruta codificada no debe saltarse el filtro. */
    @Test
    void percentEncodedPath_shouldStillRequireAToken() throws Exception {
        mvc.perform(get(URI.create("/v1/%67amification/leaderboard")))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(URI.create("/v1/gamification/streaks/%6De")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void leaderboard_shouldWorkWithAValidToken() throws Exception {
        mvc.perform(get("/v1/gamification/leaderboard")
                        .header("Authorization", "Bearer " + TestTokens.forUser("7")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userId").value("42"));
    }
}
