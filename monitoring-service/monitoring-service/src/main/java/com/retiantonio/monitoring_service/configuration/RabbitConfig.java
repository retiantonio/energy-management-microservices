package com.retiantonio.monitoring_service.configuration;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitConfig {

    public static final String SYNCHRONIZATION_EXCHANGE = "energy.synchronization";
    public static final String NOTIFICATION_EXCHANGE = "energy.notifications";
    public static final String DEVICE_SYNCHRONIZATION_QUEUE = "monitoring.device.synchronization";

    @Bean
    public Declarables monitoringTopology(@Value("${monitoring.ingest-queue}") String ingestQueueName) {
        TopicExchange synchronizationExchange = new TopicExchange(SYNCHRONIZATION_EXCHANGE);
        TopicExchange notificationExchange = new TopicExchange(NOTIFICATION_EXCHANGE);
        Queue ingestQueue = new Queue(ingestQueueName, true);
        Queue deviceQueue = new Queue(DEVICE_SYNCHRONIZATION_QUEUE, true);
        return new Declarables(
                synchronizationExchange,
                notificationExchange,
                ingestQueue,
                deviceQueue,
                BindingBuilder.bind(deviceQueue).to(synchronizationExchange).with("device.*"));
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
