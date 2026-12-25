package com.coursehub.auth.messaging;

import com.coursehub.auth.config.AuthRabbitConfig;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class RabbitAuthEventPublisher implements AuthEventPublisher {

    private static final Logger LOGGER = LoggerFactory.getLogger(RabbitAuthEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final JsonMapper jsonMapper;

    public RabbitAuthEventPublisher(RabbitTemplate rabbitTemplate, JsonMapper jsonMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public void publishUserRegistered(UserRegisteredEvent event) {
        try {
            byte[] payload = jsonMapper.writeValueAsString(event).getBytes(StandardCharsets.UTF_8);
            Message message = MessageBuilder.withBody(payload)
                    .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                    .setContentEncoding(StandardCharsets.UTF_8.name())
                    .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                    .build();
            rabbitTemplate.send(
                    AuthRabbitConfig.EVENTS_EXCHANGE,
                    AuthRabbitConfig.USER_REGISTERED_ROUTING_KEY,
                    message);
        } catch (RuntimeException exception) {
            // Registration remains available even if RabbitMQ is temporarily unreachable;
            // users-service will lazily backfill USER_PROFILE via auth.user.get RPC on demand.
            LOGGER.warn("Failed to publish auth.user.registered event for userId={}: {}",
                    event.userId(), exception.getMessage());
        }
    }
}
