package com.retiantonio.monitoring_service.repository;

import com.retiantonio.monitoring_service.model.EnergyReading;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.UUID;

public interface EnergyReadingRepository extends JpaRepository<EnergyReading, UUID> {

    boolean existsByDeviceIdAndMeasuredAt(UUID deviceId, Instant measuredAt);

}
