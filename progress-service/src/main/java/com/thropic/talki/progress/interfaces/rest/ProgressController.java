package com.thropic.talki.progress.interfaces.rest;

import com.thropic.talki.progress.domain.model.UserProgress;
import com.thropic.talki.progress.infrastructure.persistence.UserProgressRepository;
import com.thropic.talki.progress.infrastructure.security.JwtAuthenticationFilter;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/v1/progress")
public class ProgressController {

    private final UserProgressRepository progressRepository;

    public ProgressController(UserProgressRepository progressRepository) {
        this.progressRepository = progressRepository;
    }

    @Operation(summary = "Consultar el resumen de progreso de un estudiante",
            description = "Devuelve el resumen del estudiante del JWT (claim userId); un userId enviado por "
                    + "el cliente se ignora. Sin evaluaciones, el resumen está en cero. currentStreak cuenta "
                    + "sesiones, no días.")
    @ApiResponse(responseCode = "200", description = "Resumen del estudiante",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, examples = @ExampleObject("""
                    {
                      "userId": "42",
                      "totalSessions": 1,
                      "totalMinutes": 5,
                      "averageScore": 87.0,
                      "bestScore": 87,
                      "currentStreak": 1
                    }""")))
    @ApiResponse(responseCode = "401", description = "Sin token, token inválido o vencido. El mensaje va en inglés "
            + "por defecto y en español con Accept-Language: es.",
            content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, examples = @ExampleObject("""
                    { "code": "UNAUTHENTICATED", "message": "A valid token is required", "timestamp": "2026-11-30T02:37:20Z" }""")))
    @GetMapping(value = "/dashboard", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> getDashboard(
            @Parameter(hidden = true) @RequestAttribute(JwtAuthenticationFilter.USER_ID_ATTRIBUTE) String userId) {
        UserProgress progress = progressRepository.findByUserId(userId)
                .orElse(new UserProgress(userId));
        return ResponseEntity.ok(Map.of(
                "userId", userId,
                "totalSessions", progress.getTotalSessions(),
                "totalMinutes", progress.getTotalMinutes(),
                "averageScore", progress.getAverageScore(),
                "bestScore", progress.getBestScore(),
                "currentStreak", progress.getCurrentStreak()
        ));
    }
}
