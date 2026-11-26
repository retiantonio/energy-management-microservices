package com.retiantonio.device_service.configuration;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class SynchronizationConfig {

    public static final String SYNCHRONIZATION_EXCHANGE = "energy.synchronization";
    public static final String USER_SYNCHRONIZATION_QUEUE = "device.user.synchronization";
    private static final String DEVICE_SYNCHRONIZATION_QUEUE = "monitoring.device.synchronization";

    @Bean
    public Declarables synchronizationTopology() {
        TopicExchange exchange = new TopicExchange(SYNCHRONIZATION_EXCHANGE);
        Queue userQueue = new Queue(USER_SYNCHRONIZATION_QUEUE, true);
        Queue deviceQueue = new Queue(DEVICE_SYNCHRONIZATION_QUEUE, true);
        return new Declarables(
                exchange,
                userQueue,
                deviceQueue,
                BindingBuilder.bind(userQueue).to(exchange).with("user.*"),
                BindingBuilder.bind(deviceQueue).to(exchange).with("device.*"));
    }
}
