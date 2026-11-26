package com.retiantonio.monitoring_service.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record Measurement(
        Instant timestamp,
        @JsonProperty("device_id") UUID deviceId,
        @JsonProperty("measurement_value") BigDecimal value
) {}
