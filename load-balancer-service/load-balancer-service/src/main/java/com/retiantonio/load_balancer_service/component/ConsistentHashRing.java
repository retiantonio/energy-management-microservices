package com.retiantonio.load_balancer_service.component;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Map;
import java.util.TreeMap;

/**
 * Consistent hashing: every replica gets many points ("virtual nodes") on a ring of hash values.
 * A key belongs to the first replica point at or after its own hash, so the same device always
 * goes to the same replica, and adding a replica only moves the keys that land on its new points.
 */
public class ConsistentHashRing {

    private final TreeMap<Long, Integer> ring = new TreeMap<>();

    public ConsistentHashRing(int replicas, int virtualNodes) {
        if (replicas < 1 || virtualNodes < 1) {
            throw new IllegalArgumentException("Need at least one replica and one virtual node.");
        }
        for (int replica = 1; replica <= replicas; replica++) {
            for (int node = 0; node < virtualNodes; node++) {
                ring.put(hash("replica-" + replica + "#" + node), replica);
            }
        }
    }

    public int replicaFor(String key) {
        Map.Entry<Long, Integer> entry = ring.ceilingEntry(hash(key));
        return (entry != null ? entry : ring.firstEntry()).getValue();
    }

    private static long hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("MD5").digest(value.getBytes(StandardCharsets.UTF_8));
            return ByteBuffer.wrap(digest).getLong();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
