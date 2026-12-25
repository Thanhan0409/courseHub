package com.coursehub.auth.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AuthRabbitConfig {

    public static final String EVENTS_EXCHANGE = "coursehub.events";
    public static final String USER_REGISTERED_ROUTING_KEY = "auth.user.registered";

    public static final String RPC_EXCHANGE = "coursehub.rpc";
    public static final String USER_GET_ROUTING_KEY = "auth.user.get";
    public static final String USER_GET_QUEUE = "auth.rpc.user-get.queue";

    public static final String USER_PROMOTE_TEACHER_ROUTING_KEY = "auth.user.promote-teacher";
    public static final String USER_PROMOTE_TEACHER_QUEUE = "auth.rpc.user-promote-teacher.queue";

    @Bean
    TopicExchange coursehubEventsExchange() {
        return new TopicExchange(EVENTS_EXCHANGE, true, false);
    }

    @Bean
    DirectExchange coursehubRpcExchange() {
        return new DirectExchange(RPC_EXCHANGE, true, false);
    }

    @Bean
    Queue authRpcUserGetQueue() {
        return QueueBuilder.durable(USER_GET_QUEUE).build();
    }

    @Bean
    Binding authRpcUserGetBinding(Queue authRpcUserGetQueue, DirectExchange coursehubRpcExchange) {
        return BindingBuilder.bind(authRpcUserGetQueue)
                .to(coursehubRpcExchange)
                .with(USER_GET_ROUTING_KEY);
    }

    @Bean
    Queue authRpcPromoteTeacherQueue() {
        return QueueBuilder.durable(USER_PROMOTE_TEACHER_QUEUE).build();
    }

    @Bean
    Binding authRpcPromoteTeacherBinding(Queue authRpcPromoteTeacherQueue, DirectExchange coursehubRpcExchange) {
        return BindingBuilder.bind(authRpcPromoteTeacherQueue)
                .to(coursehubRpcExchange)
                .with(USER_PROMOTE_TEACHER_ROUTING_KEY);
    }
}
