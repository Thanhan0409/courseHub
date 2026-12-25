package com.coursehub.users.messaging;

import com.coursehub.users.config.UsersRabbitConfig;
import java.nio.charset.StandardCharsets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class UserRegisteredEventListener {

    private static final Logger LOGGER = LoggerFactory.getLogger(UserRegisteredEventListener.class);

    private final UserProfileSyncService userProfileSyncService;
    private final JsonMapper jsonMapper;

    public UserRegisteredEventListener(
            UserProfileSyncService userProfileSyncService,
            JsonMapper jsonMapper) {
        this.userProfileSyncService = userProfileSyncService;
        this.jsonMapper = jsonMapper;
    }

    @RabbitListener(queues = UsersRabbitConfig.USER_REGISTERED_QUEUE)
    public void onUserRegistered(Message message) {
        String body = new String(message.getBody(), StandardCharsets.UTF_8);
        UserRegisteredEvent event = jsonMapper.readValue(body, UserRegisteredEvent.class);
        if (event.userId() == null || event.email() == null) {
            throw new IllegalArgumentException("Invalid auth.user.registered event payload: missing userId or email");
        }
        userProfileSyncService.upsertProfile(
                event.userId(),
                event.email(),
                event.firstName(),
                event.lastName(),
                event.role(),
                event.status(),
                event.createdAt());
        LOGGER.debug("Synced USER_PROFILE for userId={} from auth.user.registered event", event.userId());
    }
}
