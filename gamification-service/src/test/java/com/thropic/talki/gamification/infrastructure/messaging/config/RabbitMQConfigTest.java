package com.thropic.talki.gamification.infrastructure.messaging.config;

import com.thropic.talki.gamification.domain.event.ScoringCompletedEvent;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * SB2-05-A, causa de la racha en 0: el evento real de scoring-service trae campos que
 * gamification no declara (traceId, version, scores, fillersCount...). El conversor debe
 * leerlo igual; antes lo rechazaba y la racha nunca se registraba.
 */
class RabbitMQConfigTest {

    @Test
    void messageConverter_shouldReadTheRealScoringCompletedPayload() throws IOException {
        byte[] body = new ClassPathResource("contracts/scoring.completed.v1.json")
                .getInputStream().readAllBytes();
        Message message = MessageBuilder.withBody(body)
                .setContentType("application/json")
                .setHeader("__TypeId__", "com.thropic.talki.scoring.domain.event.ScoringCompletedEvent")
                .build();
        // Lo mismo que hace @RabbitListener: el tipo sale del parámetro del método.
        message.getMessageProperties().setInferredArgumentType(ScoringCompletedEvent.class);
        Jackson2JsonMessageConverter converter = new RabbitMQConfig().messageConverter();

        Object converted = converter.fromMessage(message);

        assertThat(converted).isInstanceOf(ScoringCompletedEvent.class);
        ScoringCompletedEvent event = (ScoringCompletedEvent) converted;
        assertThat(event.getSessionId()).isEqualTo("session-contract-1");
        assertThat(event.getUserId()).isEqualTo("user-contract-1");
        assertThat(event.getOverallScore()).isEqualTo(87);
    }
}
