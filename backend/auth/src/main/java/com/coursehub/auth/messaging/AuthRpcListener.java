package com.coursehub.auth.messaging;

import com.coursehub.auth.config.AuthRabbitConfig;
import com.coursehub.auth.service.AuthService;
import java.nio.charset.StandardCharsets;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
public class AuthRpcListener {

    private final AuthService authService;
    private final JsonMapper jsonMapper;

    public AuthRpcListener(AuthService authService, JsonMapper jsonMapper) {
        this.authService = authService;
        this.jsonMapper = jsonMapper;
    }

    @RabbitListener(queues = AuthRabbitConfig.USER_GET_QUEUE)
    public Message handleGetUser(Message requestMessage) {
        AuthUserRpcRequest request = parseRequest(requestMessage);
        AuthUserSnapshotReply reply = request == null || request.userId() == null
                ? AuthUserSnapshotReply.notFound()
                : authService.getUserSnapshot(request.userId());
        return jsonMessage(reply);
    }

    @RabbitListener(queues = AuthRabbitConfig.USER_PROMOTE_TEACHER_QUEUE)
    public Message handlePromoteTeacher(Message requestMessage) {
        AuthUserRpcRequest request = parseRequest(requestMessage);
        PromoteTeacherReply reply = request == null || request.userId() == null
                ? new PromoteTeacherReply(PromoteTeacherReply.OUTCOME_USER_NOT_FOUND, null)
                : authService.promoteToTeacher(request.userId());
        return jsonMessage(reply);
    }

    private AuthUserRpcRequest parseRequest(Message message) {
        if (message == null || message.getBody() == null || message.getBody().length == 0) {
            return null;
        }
        String body = new String(message.getBody(), StandardCharsets.UTF_8);
        return jsonMapper.readValue(body, AuthUserRpcRequest.class);
    }

    private Message jsonMessage(Object payload) {
        byte[] bytes = jsonMapper.writeValueAsString(payload).getBytes(StandardCharsets.UTF_8);
        return MessageBuilder.withBody(bytes)
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setContentEncoding(StandardCharsets.UTF_8.name())
                .build();
    }
}
