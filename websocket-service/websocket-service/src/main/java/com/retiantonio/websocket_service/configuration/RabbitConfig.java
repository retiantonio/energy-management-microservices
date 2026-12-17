package com.retiantonio.websocket_service.configuration;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String NOTIFICATION_EXCHANGE = "energy.notifications";
    public static final String EVENTS_QUEUE = "websocket.events";

    @Bean
    public Declarables websocketTopology() {
        TopicExchange exchange = new TopicExchange(NOTIFICATION_EXCHANGE);
        Queue events = new Queue(EVENTS_QUEUE, true);
        return new Declarables(
                exchange,
                events,
                BindingBuilder.bind(events).to(exchange).with("notification.*"),
                BindingBuilder.bind(events).to(exchange).with("chat.*"));
    }
}
