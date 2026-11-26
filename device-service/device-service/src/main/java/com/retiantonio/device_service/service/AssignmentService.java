package com.retiantonio.device_service.service;

import com.retiantonio.device_service.component.SynchronizationPublisher;
import com.retiantonio.device_service.dto.request.AssignDeviceRequest;
import com.retiantonio.device_service.dto.response.DeviceResponse;
import com.retiantonio.device_service.exception.DeviceNotFoundException;
import com.retiantonio.device_service.model.Device;
import com.retiantonio.device_service.repository.DeviceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AssignmentService {

    private final DeviceRepository deviceRepository;
    private final DeviceOwnerService deviceOwnerService;
    private final SynchronizationPublisher synchronizationPublisher;

    // ---- PUT section -------------------------------------------------------

    @Transactional
    public DeviceResponse assign(UUID deviceId, AssignDeviceRequest request) {
        UUID userId = request.userId();
        deviceOwnerService.requireOwner(userId);
        Device device = findForUpdateOrThrow(deviceId);
        device.setOwnerUserId(userId);
        return synchronizeAssignment(device);
    }

    // ---- DELETE section ----------------------------------------------------

    @Transactional
    public DeviceResponse unassign(UUID deviceId) {
        Device device = findForUpdateOrThrow(deviceId);
        device.setOwnerUserId(null);
        return synchronizeAssignment(device);
    }

    @Transactional
    public void unassignAllFrom(UUID userId) {
        List<Device> devices = deviceRepository.findAssignedForUpdate(userId);
        devices.forEach(device -> device.setOwnerUserId(null));
        deviceRepository.flush();
        devices.forEach(device -> synchronizationPublisher.enqueue("device.updated", toResponse(device)));
    }

    // ---- GET section -------------------------------------------------------

    @Transactional(readOnly = true)
    public List<DeviceResponse> getByOwner(UUID userId) {
        return deviceRepository.findByOwnerUserId(userId).stream()
                .map(this::toResponse).toList();
    }

    // ---- HELPERS section ---------------------------------------------------

    private DeviceResponse synchronizeAssignment(Device device) {
        deviceRepository.flush();
        DeviceResponse updated = toResponse(device);
        synchronizationPublisher.enqueue("device.updated", updated);
        return updated;
    }

    private Device findForUpdateOrThrow(UUID id) {
        return deviceRepository.findForUpdate(id)
                .orElseThrow(() -> new DeviceNotFoundException("Device not found: " + id));
    }

    private DeviceResponse toResponse(Device d) {
        return new DeviceResponse(d.getId(), d.getName(), d.getDescription(),
                d.getMaxEnergyConsumption(), d.getOwnerUserId());
    }
}
