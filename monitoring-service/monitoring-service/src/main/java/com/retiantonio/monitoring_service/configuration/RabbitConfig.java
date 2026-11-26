package com.retiantonio.monitoring_service.configuration;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String SYNCHRONIZATION_EXCHANGE = "energy.synchronization";
    public static final String MEASUREMENTS_QUEUE = "monitoring.measurements";
    public static final String DEVICE_SYNCHRONIZATION_QUEUE = "monitoring.device.synchronization";

    @Bean
    public Declarables monitoringTopology() {
        TopicExchange exchange = new TopicExchange(SYNCHRONIZATION_EXCHANGE);
        Queue measurementsQueue = new Queue(MEASUREMENTS_QUEUE, true);
        Queue deviceQueue = new Queue(DEVICE_SYNCHRONIZATION_QUEUE, true);
        return new Declarables(
                exchange,
                measurementsQueue,
                deviceQueue,
                BindingBuilder.bind(deviceQueue).to(exchange).with("device.*"));
    }

    // Turns JSON messages into the listener's parameter type (Measurement, DeviceSyncEvent).
    // Messages that are not valid JSON are rejected and not redelivered.
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
