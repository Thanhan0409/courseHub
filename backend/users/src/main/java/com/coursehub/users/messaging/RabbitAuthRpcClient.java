package com.coursehub.users.messaging;

import com.coursehub.users.config.UsersRabbitConfig;
import com.coursehub.users.exception.AuthServiceUnavailableException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class RabbitAuthRpcClient implements AuthRpcClient {

    private final RabbitTemplate rabbitTemplate;
    private final JsonMapper jsonMapper;

    public RabbitAuthRpcClient(RabbitTemplate rabbitTemplate, JsonMapper jsonMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public Optional<AuthUserSnapshotReply> fetchUserSnapshot(Long userId) {
        AuthUserSnapshotReply reply = sendRpc(
                UsersRabbitConfig.USER_GET_ROUTING_KEY,
                new AuthUserRpcRequest(userId),
                AuthUserSnapshotReply.class);
        if (!reply.found() || reply.userId() == null) {
            return Optional.empty();
        }
        return Optional.of(reply);
    }

    @Override
    public PromoteTeacherReply promoteToTeacher(Long userId) {
        return sendRpc(
                UsersRabbitConfig.USER_PROMOTE_TEACHER_ROUTING_KEY,
                new AuthUserRpcRequest(userId),
                PromoteTeacherReply.class);
    }

    private <T> T sendRpc(String routingKey, Object requestPayload, Class<T> responseType) {
        try {
            byte[] payload = jsonMapper.writeValueAsString(requestPayload).getBytes(StandardCharsets.UTF_8);
            Message requestMessage = MessageBuilder.withBody(payload)
                    .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                    .setContentEncoding(StandardCharsets.UTF_8.name())
                    .build();
            Message replyMessage = rabbitTemplate.sendAndReceive(
                    UsersRabbitConfig.RPC_EXCHANGE,
                    routingKey,
                    requestMessage);
            if (replyMessage == null || replyMessage.getBody() == null || replyMessage.getBody().length == 0) {
                throw new AuthServiceUnavailableException(
                        "Timed out waiting for Auth Service response over RabbitMQ");
            }
            String replyBody = new String(replyMessage.getBody(), StandardCharsets.UTF_8);
            return jsonMapper.readValue(replyBody, responseType);
        } catch (AuthServiceUnavailableException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new AuthServiceUnavailableException(
                    "Unable to communicate with Auth Service over RabbitMQ", exception);
        }
    }
}
