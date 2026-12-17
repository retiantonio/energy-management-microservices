package com.retiantonio.load_balancer_service.component;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsistentHashRingTests {

    @Test
    void sameDeviceAlwaysGoesToTheSameReplica() {
        ConsistentHashRing ring = new ConsistentHashRing(3, 100);
        String deviceId = UUID.randomUUID().toString();

        int first = ring.replicaFor(deviceId);
        for (int i = 0; i < 20; i++) {
            assertEquals(first, ring.replicaFor(deviceId));
        }
    }

    @Test
    void spreadsDevicesOverAllReplicas() {
        ConsistentHashRing ring = new ConsistentHashRing(3, 100);
        Map<Integer, Integer> counts = new HashMap<>();
        for (int i = 0; i < 3000; i++) {
            counts.merge(ring.replicaFor(UUID.randomUUID().toString()), 1, Integer::sum);
        }

        assertEquals(3, counts.size());
        counts.values().forEach(count -> assertTrue(count > 600, "replica too empty: " + counts));
    }

    @Test
    void addingAReplicaMovesOnlySomeDevices() {
        ConsistentHashRing three = new ConsistentHashRing(3, 100);
        ConsistentHashRing four = new ConsistentHashRing(4, 100);
        int moved = 0;
        for (int i = 0; i < 2000; i++) {
            String id = UUID.randomUUID().toString();
            int after = four.replicaFor(id);
            if (after != three.replicaFor(id)) {
                moved++;
                assertEquals(4, after, "a device moved between old replicas");
            }
        }

        assertTrue(moved < 800, "too many devices moved: " + moved);
    }
}
