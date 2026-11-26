package com.retiantonio.monitoring_service.controller;

import com.retiantonio.monitoring_service.dto.response.DailyConsumptionResponse;
import com.retiantonio.monitoring_service.service.ConsumptionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/monitoring/devices")
@RequiredArgsConstructor
@Tag(name = "Monitoring", description = "Energy consumption history")
public class ConsumptionController {

    private final ConsumptionService consumptionService;

    // ---- GET section -------------------------------------------------------

    @Operation(summary = "Get the daily consumption of a device",
            description = "24 hourly totals in kWh for one local date. Only the device's owner.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Hourly totals for the day"),
            @ApiResponse(responseCode = "400", description = "Invalid date or time zone"),
            @ApiResponse(responseCode = "401", description = "Not authenticated"),
            @ApiResponse(responseCode = "404", description = "Device not found or not yours")})

    @GetMapping("/{deviceId}/consumption")
    @PreAuthorize("hasAnyRole('ADMIN','CLIENT')")
    public ResponseEntity<DailyConsumptionResponse> getDailyConsumption(
            @Parameter(description = "Device UUID") @PathVariable UUID deviceId,
            @Parameter(description = "Date, e.g. 2026-11-23")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @Parameter(description = "Time zone, e.g. Europe/Bucharest")
            @RequestParam(defaultValue = "UTC") String zone,
            @Parameter(hidden = true) Authentication auth) {

        UUID userId = UUID.fromString(auth.getName());
        return ResponseEntity.ok(consumptionService.getDailyConsumption(deviceId, userId, date, zone));
    }
}
