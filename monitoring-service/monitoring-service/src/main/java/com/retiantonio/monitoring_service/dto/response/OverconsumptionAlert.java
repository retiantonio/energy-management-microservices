package com.retiantonio.monitoring_service.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record OverconsumptionAlert(
        UUID userId,
        UUID deviceId,
        String deviceName,
        Instant hourStart,
        BigDecimal consumptionKwh,
        double maxEnergyConsumption
) {}