package com.retiantonio.monitoring_service.component;

import com.retiantonio.monitoring_service.configuration.RabbitConfig;
import com.retiantonio.monitoring_service.dto.request.DeviceSyncEvent;
import com.retiantonio.monitoring_service.model.MonitoredDevice;
import com.retiantonio.monitoring_service.repository.MonitoredDeviceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class DeviceSynchronizationListener {

    private final MonitoredDeviceRepository deviceRepository;

    @RabbitListener(queues = RabbitConfig.DEVICE_SYNCHRONIZATION_QUEUE)
    public void synchronizeDevice(DeviceSyncEvent event,
                                  @Header(AmqpHeaders.RECEIVED_ROUTING_KEY) String routingKey) {

        log.info("Received from monitoring.device.synchronization routingKey={} event={}", routingKey, event);

        if (event.id() == null) {
            throw new AmqpRejectAndDontRequeueException("Device synchronization is missing the device ID.");
        }

        switch (routingKey) {
            case "device.created", "device.updated" -> deviceRepository.save(toDevice(event));
            case "device.deleted" -> deviceRepository.deleteById(event.id());
            default -> throw new AmqpRejectAndDontRequeueException("Unknown device synchronization event.");
        }
    }

    private MonitoredDevice toDevice(DeviceSyncEvent event) {
        if (event.name() == null || event.maxEnergyConsumption() == null) {
            throw new AmqpRejectAndDontRequeueException("Invalid device synchronization data.");
        }
        return new MonitoredDevice(event.id(), event.name(), event.description(),
                event.maxEnergyConsumption(), event.ownerUserId());
    }
}
