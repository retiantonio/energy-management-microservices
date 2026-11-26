package com.retiantonio.monitoring_service.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Entity
@Table(name = "monitored_devices")

@Getter @Setter @NoArgsConstructor @AllArgsConstructor
public class MonitoredDevice {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String name;

    private String description;

    @Column(name = "max_energy_consumption", nullable = false)
    private double maxEnergyConsumption;

    @Column(name = "owner_user_id")
    private UUID ownerUserId;
}
