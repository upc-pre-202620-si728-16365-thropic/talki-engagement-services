package com.thropic.talki.gamification.infrastructure.messaging.config;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.retry.RejectAndDontRequeueRecoverer;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE      = "talki.events";
    public static final String DLX           = "talki.dlx";
    public static final String QUEUE_IN      = "gamification.score-ready";
    public static final String QUEUE_DLQ     = "gamification.score-ready.dlq";
    public static final String ROUTING_IN    = "scoring.completed";
    public static final String ROUTING_OUT   = "achievement.unlocked";

    @Bean
    public TopicExchange talkiEventsExchange() {
        return ExchangeBuilder.topicExchange(EXCHANGE).durable(true).build();
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return ExchangeBuilder.directExchange(DLX).durable(true).build();
    }

    @Bean
    public Queue gamificationQueue() {
        return QueueBuilder.durable(QUEUE_IN)
                .withArgument("x-dead-letter-exchange", DLX)
                .withArgument("x-dead-letter-routing-key", QUEUE_IN + ".dlq")
                .withArgument("x-message-ttl", 300000)
                .build();
    }

    @Bean
    public Binding gamificationBinding() {
        return BindingBuilder.bind(gamificationQueue()).to(talkiEventsExchange()).with(ROUTING_IN);
    }

    @Bean
    public Queue gamificationDeadLetterQueue() {
        return QueueBuilder.durable(QUEUE_DLQ).build();
    }

    /**
     * Un fallo persistente queda aquí, visible. Antes no había cola ligada al DLX con esta
     * clave: el evento rechazado se descartaba sin dejar rastro.
     */
    @Bean
    public Binding gamificationDeadLetterBinding() {
        return BindingBuilder.bind(gamificationDeadLetterQueue()).to(deadLetterExchange()).with(QUEUE_DLQ);
    }

    @Bean
    public Jackson2JsonMessageConverter messageConverter() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        // SB2-05-A: lector tolerante. scoring.completed publica traceId, version, scores,
        // fillersCount... que esta proyección no usa. Con el valor por defecto (fallar ante
        // campos desconocidos) cada evento real se rechazaba al convertirlo y la racha
        // nunca se registraba: se quedaba en 0 en el entorno desplegado.
        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        return new Jackson2JsonMessageConverter(mapper);
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(messageConverter());
        // Fallo transitorio: 3 intentos. Fallo persistente: a la cola de fallos, sin reencolar.
        factory.setDefaultRequeueRejected(false);
        factory.setAdviceChain(RetryInterceptorBuilder.stateless()
                .maxAttempts(3)
                .backOffOptions(200, 2.0, 1000)
                .recoverer(new RejectAndDontRequeueRecoverer())
                .build());
        return factory;
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter());
        return template;
    }
}
