package com.retiantonio.monitoring_service.component;

import com.retiantonio.monitoring_service.configuration.RabbitConfig;
import com.retiantonio.monitoring_service.dto.response.OverconsumptionAlert;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationPublisher {

    private final RabbitTemplate rabbitTemplate;

    public void publishOverconsumption(OverconsumptionAlert alert) {
        rabbitTemplate.convertAndSend(RabbitConfig.NOTIFICATION_EXCHANGE, "notification.overconsumption", alert);
        log.info("Sent overconsumption alert deviceId={} hour={} consumption={} limit={}",
                alert.deviceId(), alert.hourStart(), alert.consumptionKwh(), alert.maxEnergyConsumption());
    }
}
