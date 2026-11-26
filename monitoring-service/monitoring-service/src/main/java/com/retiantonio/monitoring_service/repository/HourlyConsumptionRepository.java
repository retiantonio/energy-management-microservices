package com.retiantonio.monitoring_service.repository;

import com.retiantonio.monitoring_service.model.HourlyConsumption;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface HourlyConsumptionRepository extends JpaRepository<HourlyConsumption, HourlyConsumption.Key> {

    @Query("SELECT h FROM HourlyConsumption h "
            + "WHERE h.deviceId = :deviceId AND h.hourStart >= :start AND h.hourStart < :end")
    List<HourlyConsumption> findBetween(@Param("deviceId") UUID deviceId,
                                        @Param("start") Instant start,
                                        @Param("end") Instant end);
}
