package com.retiantonio.monitoring_service.service;

import com.retiantonio.monitoring_service.component.DeviceClient;
import com.retiantonio.monitoring_service.component.NotificationPublisher;
import com.retiantonio.monitoring_service.dto.request.Measurement;
import com.retiantonio.monitoring_service.dto.response.DailyConsumptionResponse;
import com.retiantonio.monitoring_service.dto.response.DailyConsumptionResponse.Hour;
import com.retiantonio.monitoring_service.dto.response.OverconsumptionAlert;
import com.retiantonio.monitoring_service.exception.DeviceNotFoundException;
import com.retiantonio.monitoring_service.exception.InvalidTimeZoneException;
import com.retiantonio.monitoring_service.model.EnergyReading;
import com.retiantonio.monitoring_service.model.HourlyConsumption;
import com.retiantonio.monitoring_service.repository.EnergyReadingRepository;
import com.retiantonio.monitoring_service.repository.HourlyConsumptionRepository;
import com.retiantonio.monitoring_service.repository.MonitoredDeviceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ConsumptionService {

    private final DeviceClient deviceClient;
    private final EnergyReadingRepository readingRepository;
    private final HourlyConsumptionRepository hourlyRepository;

    private final MonitoredDeviceRepository deviceRepository;
    private final NotificationPublisher notificationPublisher;

    // ---- POST section ------------------------------------------------------

    @Transactional
    public void record(Measurement measurement) {
        UUID deviceId = measurement.deviceId();
        Instant measuredAt = measurement.timestamp().truncatedTo(ChronoUnit.MICROS);

        if (readingRepository.existsByDeviceIdAndMeasuredAt(deviceId, measuredAt)) {
            return;
        }
        readingRepository.save(new EnergyReading(deviceId, measuredAt, measurement.value()));

        Instant hourStart = measuredAt.truncatedTo(ChronoUnit.HOURS);
        HourlyConsumption hour = hourlyRepository.findById(new HourlyConsumption.Key(deviceId, hourStart))
                .orElseGet(() -> new HourlyConsumption(deviceId, hourStart, BigDecimal.ZERO));
        BigDecimal before = hour.getConsumptionKwh();
        hour.setConsumptionKwh(before.add(measurement.value()));
        hourlyRepository.save(hour);

        checkOverconsumption(deviceId, hourStart, before, hour.getConsumptionKwh());
    }

    // ---- GET section -------------------------------------------------------

    public DailyConsumptionResponse getDailyConsumption(UUID deviceId, UUID userId, LocalDate date, String zoneName) {
        ZoneId zone = parseZone(zoneName);

        if (!userId.equals(deviceClient.getOwnerId(deviceId))) {
            throw new DeviceNotFoundException("Device not found: " + deviceId + ".");
        }

        Instant dayStart = date.atStartOfDay(zone).toInstant();
        Instant nextDayStart = date.plusDays(1).atStartOfDay(zone).toInstant();

        BigDecimal[] totals = new BigDecimal[24];
        Arrays.fill(totals, BigDecimal.ZERO);
        for (HourlyConsumption hour : hourlyRepository.findBetween(deviceId, dayStart, nextDayStart)) {
            int localHour = hour.getHourStart().atZone(zone).getHour();
            totals[localHour] = totals[localHour].add(hour.getConsumptionKwh());
        }

        List<Hour> hours = new ArrayList<>();
        for (int hour = 0; hour < 24; hour++) {
            hours.add(new Hour(hour, totals[hour]));
        }
        return new DailyConsumptionResponse(deviceId, date, zone.getId(), hours);
    }

    // ---- HELPERS section ---------------------------------------------------

    private void checkOverconsumption(UUID deviceId, Instant hourStart, BigDecimal before, BigDecimal after) {
        deviceRepository.findById(deviceId).ifPresent(device -> {
            BigDecimal limit = BigDecimal.valueOf(device.getMaxEnergyConsumption());
            if (device.getOwnerUserId() != null && before.compareTo(limit) <= 0 && after.compareTo(limit) > 0) {
                notificationPublisher.publishOverconsumption(new OverconsumptionAlert(
                        device.getOwnerUserId(), deviceId, device.getName(), hourStart,
                        after, device.getMaxEnergyConsumption()));
            }
        });
    }

    private ZoneId parseZone(String zoneName) {
        try {
            return ZoneId.of(zoneName);
        } catch (DateTimeException e) {
            throw new InvalidTimeZoneException("Invalid time zone: " + zoneName + ".");
        }
    }
}
