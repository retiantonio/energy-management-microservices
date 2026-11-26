package com.retiantonio.monitoring_service.repository;

import com.retiantonio.monitoring_service.model.MonitoredDevice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface MonitoredDeviceRepository extends JpaRepository<MonitoredDevice, UUID> {
}
