package com.retiantonio.device_service.service;

import com.retiantonio.device_service.component.UserClient;
import com.retiantonio.device_service.exception.UserNotFoundException;
import com.retiantonio.device_service.repository.SynchronizedUserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class DeviceOwnerService {

    private final SynchronizedUserRepository userRepository;
    private final UserClient userClient;

    @Transactional(propagation = Propagation.MANDATORY)
    public void requireOwner(UUID userId) {
        boolean active = userRepository.findActiveForUpdate(userId)
                .orElseGet(() -> lookUpExistingUser(userId));
        if (!active) {
            throw new UserNotFoundException("User not found: " + userId + ".");
        }
    }

    private boolean lookUpExistingUser(UUID userId) {
        // A newly created or preexisting user may not yet be present in the local projection.
        if (!userClient.exists(userId)) {
            return false;
        }
        userRepository.remember(userId);
        return userRepository.findActiveForUpdate(userId).orElse(false);
    }
}
