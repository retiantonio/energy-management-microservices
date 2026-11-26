package com.retiantonio.monitoring_service.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record DailyConsumptionResponse(
        UUID deviceId,
        LocalDate date,
        String zone,
        List<Hour> hours
) {

    public record Hour(int hour, BigDecimal consumptionKwh) {}
}
