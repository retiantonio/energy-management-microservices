package com.retiantonio.monitoring_service.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Total energy used by a device during one UTC hour.
 */
@Entity
@Table(name = "hourly_consumption")
@IdClass(HourlyConsumption.Key.class)

@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class HourlyConsumption {

    @Id
    @Column(name = "device_id")
    private UUID deviceId;

    @Id
    @Column(name = "hour_start")
    private Instant hourStart;

    @Column(name = "consumption_kwh", nullable = false)
    private BigDecimal consumptionKwh;

    // The table's primary key is (device_id, hour_start).
    @Data @NoArgsConstructor @AllArgsConstructor
    public static class Key implements Serializable {
        private UUID deviceId;
        private Instant hourStart;
    }
}
