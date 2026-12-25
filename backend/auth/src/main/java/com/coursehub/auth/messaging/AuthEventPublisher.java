package com.coursehub.auth.messaging;

public interface AuthEventPublisher {

    void publishUserRegistered(UserRegisteredEvent event);
}
