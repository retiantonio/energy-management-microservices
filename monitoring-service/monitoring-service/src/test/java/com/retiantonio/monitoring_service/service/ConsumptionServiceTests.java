package com.retiantonio.monitoring_service.service;

import com.retiantonio.monitoring_service.component.DeviceClient;
import com.retiantonio.monitoring_service.component.NotificationPublisher;
import com.retiantonio.monitoring_service.dto.request.Measurement;
import com.retiantonio.monitoring_service.dto.response.DailyConsumptionResponse;
import com.retiantonio.monitoring_service.dto.response.OverconsumptionAlert;
import com.retiantonio.monitoring_service.exception.DeviceNotFoundException;
import com.retiantonio.monitoring_service.model.EnergyReading;
import com.retiantonio.monitoring_service.model.HourlyConsumption;
import com.retiantonio.monitoring_service.model.MonitoredDevice;
import com.retiantonio.monitoring_service.repository.EnergyReadingRepository;
import com.retiantonio.monitoring_service.repository.HourlyConsumptionRepository;
import com.retiantonio.monitoring_service.repository.MonitoredDeviceRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ConsumptionServiceTests {

    private final DeviceClient deviceClient = mock(DeviceClient.class);
    private final EnergyReadingRepository readingRepository = mock(EnergyReadingRepository.class);
    private final HourlyConsumptionRepository hourlyRepository = mock(HourlyConsumptionRepository.class);
    private final MonitoredDeviceRepository deviceRepository = mock(MonitoredDeviceRepository.class);
    private final NotificationPublisher notificationPublisher = mock(NotificationPublisher.class);
    private final ConsumptionService service = new ConsumptionService(
            deviceClient, readingRepository, hourlyRepository, deviceRepository, notificationPublisher);

    private final UUID deviceId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    // ---- record ------------------------------------------------------------

    @Test
    void addsNewMeasurementToItsHour() {
        Instant time = Instant.parse("2026-11-23T10:15:00Z");
        Instant hourStart = Instant.parse("2026-11-23T10:00:00Z");
        when(hourlyRepository.findById(new HourlyConsumption.Key(deviceId, hourStart)))
                .thenReturn(Optional.of(new HourlyConsumption(deviceId, hourStart, new BigDecimal("1.0"))));

        service.record(new Measurement(time, deviceId, new BigDecimal("0.5")));

        verify(readingRepository).save(any(EnergyReading.class));
        ArgumentCaptor<HourlyConsumption> saved = ArgumentCaptor.forClass(HourlyConsumption.class);
        verify(hourlyRepository).save(saved.capture());
        assertEquals(new BigDecimal("1.5"), saved.getValue().getConsumptionKwh());
    }

    @Test
    void ignoresMeasurementThatWasAlreadyRecorded() {
        Instant time = Instant.parse("2026-11-23T10:15:00Z");
        when(readingRepository.existsByDeviceIdAndMeasuredAt(deviceId, time)).thenReturn(true);

        service.record(new Measurement(time, deviceId, new BigDecimal("0.5")));

        verify(readingRepository, never()).save(any());
        verifyNoInteractions(hourlyRepository);
    }

    // ---- overconsumption ---------------------------------------------------

    @Test
    void alertsWhenHourlyTotalGoesOverTheLimit() {
        Instant time = Instant.parse("2026-11-23T10:50:00Z");
        Instant hourStart = Instant.parse("2026-11-23T10:00:00Z");
        when(hourlyRepository.findById(new HourlyConsumption.Key(deviceId, hourStart)))
                .thenReturn(Optional.of(new HourlyConsumption(deviceId, hourStart, new BigDecimal("1.8"))));
        when(deviceRepository.findById(deviceId))
                .thenReturn(Optional.of(new MonitoredDevice(deviceId, "Heater", null, 2.0, userId)));

        service.record(new Measurement(time, deviceId, new BigDecimal("0.5")));

        ArgumentCaptor<OverconsumptionAlert> alert = ArgumentCaptor.forClass(OverconsumptionAlert.class);
        verify(notificationPublisher).publishOverconsumption(alert.capture());
        assertEquals(userId, alert.getValue().userId());
        assertEquals(new BigDecimal("2.3"), alert.getValue().consumptionKwh());
    }

    @Test
    void alertsOnlyOncePerHour() {
        Instant time = Instant.parse("2026-11-23T10:55:00Z");
        Instant hourStart = Instant.parse("2026-11-23T10:00:00Z");
        when(hourlyRepository.findById(new HourlyConsumption.Key(deviceId, hourStart)))
                .thenReturn(Optional.of(new HourlyConsumption(deviceId, hourStart, new BigDecimal("2.3"))));
        when(deviceRepository.findById(deviceId))
                .thenReturn(Optional.of(new MonitoredDevice(deviceId, "Heater", null, 2.0, userId)));

        service.record(new Measurement(time, deviceId, new BigDecimal("0.5")));

        verifyNoInteractions(notificationPublisher);
    }

    @Test
    void doesNotAlertForUnassignedDevice() {
        Instant time = Instant.parse("2026-11-23T10:50:00Z");
        when(deviceRepository.findById(deviceId))
                .thenReturn(Optional.of(new MonitoredDevice(deviceId, "Heater", null, 0.1, null)));

        service.record(new Measurement(time, deviceId, new BigDecimal("0.5")));

        verifyNoInteractions(notificationPublisher);
    }

    // ---- getDailyConsumption ---------------------------------------------

    @Test
    void movesUtcHoursToLocalClockHours() {
        Instant start = Instant.parse("2026-11-22T22:00:00Z");   // 00:00 in Bucharest
        Instant end = Instant.parse("2026-11-23T22:00:00Z");
        when(deviceClient.getOwnerId(deviceId)).thenReturn(userId);
        when(hourlyRepository.findBetween(deviceId, start, end)).thenReturn(List.of(
                new HourlyConsumption(deviceId, start, new BigDecimal("0.25")),
                new HourlyConsumption(deviceId, Instant.parse("2026-11-23T21:00:00Z"), new BigDecimal("0.5"))));

        DailyConsumptionResponse result =
                service.getDailyConsumption(deviceId, userId, LocalDate.parse("2026-11-23"), "Europe/Bucharest");

        assertEquals(24, result.hours().size());
        assertEquals(new BigDecimal("0.25"), result.hours().get(0).consumptionKwh());
        assertEquals(BigDecimal.ZERO, result.hours().get(1).consumptionKwh());
        assertEquals(new BigDecimal("0.5"), result.hours().get(23).consumptionKwh());
    }

    @Test
    void addsUpTheRepeatedHourWhenClocksGoBack() {
        Instant start = Instant.parse("2026-10-24T21:00:00Z");   // 25 Oct has 25 hours in Bucharest
        Instant end = Instant.parse("2026-10-25T22:00:00Z");
        when(deviceClient.getOwnerId(deviceId)).thenReturn(userId);
        when(hourlyRepository.findBetween(deviceId, start, end)).thenReturn(List.of(
                new HourlyConsumption(deviceId, Instant.parse("2026-10-25T00:00:00Z"), new BigDecimal("0.2")),
                new HourlyConsumption(deviceId, Instant.parse("2026-10-25T01:00:00Z"), new BigDecimal("0.3"))));

        DailyConsumptionResponse result =
                service.getDailyConsumption(deviceId, userId, LocalDate.parse("2026-10-25"), "Europe/Bucharest");

        assertEquals(24, result.hours().size());
        assertEquals(new BigDecimal("0.5"), result.hours().get(3).consumptionKwh());
    }

    @Test
    void hidesDevicesOfOtherUsers() {
        when(deviceClient.getOwnerId(deviceId)).thenReturn(UUID.randomUUID());

        assertThrows(DeviceNotFoundException.class,
                () -> service.getDailyConsumption(deviceId, userId, LocalDate.parse("2026-11-23"), "UTC"));
        verifyNoInteractions(hourlyRepository);
    }
}
