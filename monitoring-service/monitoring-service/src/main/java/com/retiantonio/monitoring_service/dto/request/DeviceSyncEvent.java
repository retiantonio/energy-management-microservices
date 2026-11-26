package com.retiantonio.monitoring_service.dto.request;

import java.util.UUID;

public record DeviceSyncEvent(
        UUID id,
        String name,
        String description,
        Double maxEnergyConsumption,
        UUID ownerUserId
) {}
