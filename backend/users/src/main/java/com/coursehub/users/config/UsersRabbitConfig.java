package com.coursehub.users.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class UsersRabbitConfig {

    public static final String EVENTS_EXCHANGE = "coursehub.events";
    public static final String USER_REGISTERED_ROUTING_KEY = "auth.user.registered";
    public static final String USER_REGISTERED_QUEUE = "users.auth-user-registered.queue";

    public static final String DLX_EXCHANGE = "coursehub.dlx";
    public static final String USER_REGISTERED_DLQ = "users.auth-user-registered.dlq";

    public static final String RPC_EXCHANGE = "coursehub.rpc";
    public static final String USER_GET_ROUTING_KEY = "auth.user.get";
    public static final String USER_PROMOTE_TEACHER_ROUTING_KEY = "auth.user.promote-teacher";

    @Bean
    TopicExchange coursehubEventsExchange() {
        return new TopicExchange(EVENTS_EXCHANGE, true, false);
    }

    @Bean
    DirectExchange coursehubDlxExchange() {
        return new DirectExchange(DLX_EXCHANGE, true, false);
    }

    @Bean
    DirectExchange coursehubRpcExchange() {
        return new DirectExchange(RPC_EXCHANGE, true, false);
    }

    @Bean
    Queue userRegisteredDlq() {
        return QueueBuilder.durable(USER_REGISTERED_DLQ).build();
    }

    @Bean
    Binding userRegisteredDlqBinding(Queue userRegisteredDlq, DirectExchange coursehubDlxExchange) {
        return BindingBuilder.bind(userRegisteredDlq)
                .to(coursehubDlxExchange)
                .with(USER_REGISTERED_DLQ);
    }

    @Bean
    Queue userRegisteredQueue() {
        return QueueBuilder.durable(USER_REGISTERED_QUEUE)
                .deadLetterExchange(DLX_EXCHANGE)
                .deadLetterRoutingKey(USER_REGISTERED_DLQ)
                .build();
    }

    @Bean
    Binding userRegisteredBinding(Queue userRegisteredQueue, TopicExchange coursehubEventsExchange) {
        return BindingBuilder.bind(userRegisteredQueue)
                .to(coursehubEventsExchange)
                .with(USER_REGISTERED_ROUTING_KEY);
    }
}
