package com.retiantonio.monitoring_service.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "energy_readings")

@Getter @Setter @NoArgsConstructor
public class EnergyReading {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "device_id", nullable = false)
    private UUID deviceId;

    @Column(name = "measured_at", nullable = false)
    private Instant measuredAt;

    @Column(name = "measurement_value", nullable = false)
    private BigDecimal measurementValue;

    public EnergyReading(UUID deviceId, Instant measuredAt, BigDecimal measurementValue) {
        this.deviceId = deviceId;
        this.measuredAt = measuredAt;
        this.measurementValue = measurementValue;
    }
}
