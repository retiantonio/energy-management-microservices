package com.retiantonio.monitoring_service.controller;

import com.retiantonio.monitoring_service.component.DeviceClient;
import com.retiantonio.monitoring_service.component.NotificationPublisher;
import com.retiantonio.monitoring_service.repository.MonitoredDeviceRepository;
import com.retiantonio.monitoring_service.configuration.SecurityConfig;
import com.retiantonio.monitoring_service.exception.DeviceNotFoundException;
import com.retiantonio.monitoring_service.exception.GlobalExceptionHandler;
import com.retiantonio.monitoring_service.exception.ServiceUnavailableException;
import com.retiantonio.monitoring_service.repository.EnergyReadingRepository;
import com.retiantonio.monitoring_service.repository.HourlyConsumptionRepository;
import com.retiantonio.monitoring_service.service.ConsumptionService;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.web.SpringJUnitWebConfig;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringJUnitWebConfig(ConsumptionControllerTests.WebConfig.class)
@TestPropertySource(properties = "internal.api-key=test-internal-key")
class ConsumptionControllerTests {

    private static final String PATH = "/monitoring/devices/{deviceId}/consumption";

    private final UUID deviceId = UUID.randomUUID();
    private final UUID userId = UUID.randomUUID();

    @Autowired
    private WebApplicationContext context;

    @MockitoBean
    private DeviceClient deviceClient;

    @MockitoBean
    private EnergyReadingRepository readingRepository;

    @MockitoBean
    private HourlyConsumptionRepository hourlyRepository;

    @MockitoBean
    private MonitoredDeviceRepository deviceRepository;

    @MockitoBean
    private NotificationPublisher notificationPublisher;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.webAppContextSetup(context)
                .addFilters(context.getBean("springSecurityFilterChain", Filter.class))
                .build();
    }

    @Test
    void returns24HoursForTheOwner() throws Exception {
        when(deviceClient.getOwnerId(deviceId)).thenReturn(userId);
        when(hourlyRepository.findBetween(eq(deviceId), any(), any())).thenReturn(List.of());

        mvc.perform(asClient().param("date", "2026-11-23"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.deviceId").value(deviceId.toString()))
                .andExpect(jsonPath("$.zone").value("UTC"))
                .andExpect(jsonPath("$.hours.length()").value(24));
    }

    @Test
    void rejectsRequestWithoutGatewayHeaders() throws Exception {
        mvc.perform(get(PATH, deviceId).param("date", "2026-11-23"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rejectsServiceToServiceCalls() throws Exception {
        mvc.perform(get(PATH, deviceId).header("X-Internal-Key", "test-internal-key").param("date", "2026-11-23"))
                .andExpect(status().isForbidden());
    }

    @Test
    void rejectsInvalidDateAndTimeZone() throws Exception {
        mvc.perform(asClient().param("date", "not-a-date"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid value for parameter 'date'."));

        mvc.perform(asClient().param("date", "2026-11-23").param("zone", "Mars/Base"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid time zone: Mars/Base."));

        mvc.perform(asClient())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Parameter 'date' is required."));

        verifyNoInteractions(deviceClient);
    }

    @Test
    void mapsDeviceServiceErrors() throws Exception {
        doThrow(new DeviceNotFoundException("Device not found.")).when(deviceClient).getOwnerId(deviceId);
        mvc.perform(asClient().param("date", "2026-11-23"))
                .andExpect(status().isNotFound());

        doThrow(new ServiceUnavailableException("Device service is unavailable.")).when(deviceClient).getOwnerId(deviceId);
        mvc.perform(asClient().param("date", "2026-11-23"))
                .andExpect(status().isServiceUnavailable());
    }

    private MockHttpServletRequestBuilder asClient() {
        return get(PATH, deviceId)
                .header("X-User-Id", userId.toString())
                .header("X-User-Role", "CLIENT");
    }

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @Import({SecurityConfig.class, ConsumptionController.class, ConsumptionService.class,
            GlobalExceptionHandler.class})
    static class WebConfig {
    }
}
