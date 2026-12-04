package com.thropic.talki.gamification.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * Reloj del servicio en hora de Lima: el "día" de la racha es el día del estudiante,
 * no el del servidor (Railway corre en UTC, así que una sesión a las 8 p. m. en Lima
 * caía en el día siguiente).
 */
@Configuration
public class ClockConfig {

    public static final ZoneId LIMA = ZoneId.of("America/Lima");

    @Bean
    public Clock clock() {
        return Clock.system(LIMA);
    }
}
