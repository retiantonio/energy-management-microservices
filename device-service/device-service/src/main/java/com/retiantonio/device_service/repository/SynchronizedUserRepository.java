package com.retiantonio.device_service.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
public class SynchronizedUserRepository {

    private final JdbcClient jdbcClient;

    public Optional<Boolean> findActiveForUpdate(UUID userId) {
        return jdbcClient.sql("SELECT active FROM synchronized_users WHERE id = :id FOR UPDATE")
                .param("id", userId)
                .query(Boolean.class)
                .optional();
    }

    public void remember(UUID userId) {
        jdbcClient.sql("""
                INSERT INTO synchronized_users (id, active) VALUES (:id, true)
                ON CONFLICT (id) DO NOTHING
                """).param("id", userId).update();
    }

    public void deactivate(UUID userId) {
        jdbcClient.sql("""
                INSERT INTO synchronized_users (id, active) VALUES (:id, false)
                ON CONFLICT (id) DO UPDATE SET active = false
                """).param("id", userId).update();
    }
}
