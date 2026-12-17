package com.retiantonio.monitoring_service.component;

import com.retiantonio.monitoring_service.dto.request.Measurement;
import com.retiantonio.monitoring_service.service.ConsumptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class MeasurementListener {

    private static final BigDecimal MAX_VALUE = new BigDecimal("1000000000");

    private final ConsumptionService consumptionService;

    @Value("${monitoring.ingest-queue}")
    private String ingestQueue;

    @RabbitListener(queues = "${monitoring.ingest-queue}")
    public void receiveMeasurement(Measurement measurement) {

        log.info("Received from {} deviceId={} timestamp={} value={}", ingestQueue,
                measurement.deviceId(), measurement.timestamp(), measurement.value());

        if (measurement.deviceId() == null || measurement.timestamp() == null || measurement.value() == null
                || measurement.value().signum() < 0 || measurement.value().compareTo(MAX_VALUE) >= 0) {
            throw new AmqpRejectAndDontRequeueException("Invalid measurement.");
        }
        consumptionService.record(measurement);
    }
}
