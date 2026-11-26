package com.retiantonio.device_service.service;

import com.retiantonio.device_service.component.SynchronizationPublisher;
import com.retiantonio.device_service.dto.request.CreateDeviceRequest;
import com.retiantonio.device_service.dto.request.UpdateDeviceRequest;
import com.retiantonio.device_service.dto.response.DeviceOwnerResponse;
import com.retiantonio.device_service.dto.response.DeviceResponse;
import com.retiantonio.device_service.exception.DeviceNotFoundException;
import com.retiantonio.device_service.model.Device;
import com.retiantonio.device_service.repository.DeviceRepository;
import com.retiantonio.device_service.repository.DeviceSpecs;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DeviceService {

    private final DeviceRepository deviceRepository;
    private final DeviceOwnerService deviceOwnerService;
    private final SynchronizationPublisher synchronizationPublisher;

    // ---- POST section ------------------------------------------------------

    @Transactional
    public DeviceResponse create(CreateDeviceRequest request) {
        UUID ownerUserId = request.ownerUserId();
        if (ownerUserId != null) {
            deviceOwnerService.requireOwner(ownerUserId);
        }

        Device newDevice = new Device();
        newDevice.setName(request.name());
        newDevice.setDescription(request.description());
        newDevice.setMaxEnergyConsumption(request.maxEnergyConsumption());
        newDevice.setOwnerUserId(request.ownerUserId());

        DeviceResponse created = toResponse(deviceRepository.saveAndFlush(newDevice));
        synchronizationPublisher.enqueue("device.created", created);
        return created;
    }

    // ---- PUT section -------------------------------------------------------

    @Transactional
    public DeviceResponse update(UUID uuid, UpdateDeviceRequest request) {
        Device toUpdateDevice = findForUpdateOrThrow(uuid);

        if(hasText(request.name())) {
            toUpdateDevice.setName(request.name());
        }

        if(hasText(request.description())) {
            toUpdateDevice.setDescription(request.description());
        }

        if(request.maxEnergyConsumption() != null) {
            toUpdateDevice.setMaxEnergyConsumption(request.maxEnergyConsumption());
        }

        deviceRepository.flush();
        DeviceResponse updated = toResponse(toUpdateDevice);
        synchronizationPublisher.enqueue("device.updated", updated);
        return updated;
    }

    // ---- DELETE section ----------------------------------------------------

    @Transactional
    public void delete(UUID uuid) {
        Device toDeleteDevice = findForUpdateOrThrow(uuid);
        deviceRepository.delete(toDeleteDevice);
        deviceRepository.flush();
        synchronizationPublisher.enqueue("device.deleted", Map.of("id", uuid));
    }

    // ---- GET section -------------------------------------------------------

    @Transactional(readOnly = true)
    public DeviceOwnerResponse getOwner(UUID id) {
        Device device = deviceRepository.findById(id)
                .orElseThrow(() -> new DeviceNotFoundException("Device not found: " + id + "."));
        return new DeviceOwnerResponse(device.getOwnerUserId());
    }

    public  List<DeviceResponse> search(UUID ownerId, String name, Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));

        UUID effectiveOwner = ownerId;
        if (!admin) {
            UUID self = UUID.fromString(authentication.getName());
            if (ownerId != null && !ownerId.equals(self)) {
                throw new AccessDeniedException("Clients can only view their own devices.");
            }
            effectiveOwner = self;
        }

        return deviceRepository.findAll(DeviceSpecs.filter(effectiveOwner, name))
                .stream().map(this::toResponse).toList();
    }


    // ---- HELPERS section ---------------------------------------------------

    private Device findForUpdateOrThrow(UUID id) {
        return deviceRepository.findForUpdate(id)
                .orElseThrow(() -> new DeviceNotFoundException("Device not found: " + id + "."));
    }

    private DeviceResponse toResponse(Device d) {
        return new DeviceResponse(d.getId(), d.getName(), d.getDescription(),
                d.getMaxEnergyConsumption(), d.getOwnerUserId());
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }
}
