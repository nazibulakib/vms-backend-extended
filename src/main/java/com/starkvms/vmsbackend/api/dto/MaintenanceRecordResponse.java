package com.starkvms.vmsbackend.api.dto;

import com.starkvms.vmsbackend.infrastructure.persistence.entity.MaintenanceRecordEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record MaintenanceRecordResponse(
        Long id,
        Long vehicleId,
        LocalDate serviceDate,
        String maintenanceType,
        BigDecimal cost,
        String vendor,
        String notes,
        Instant createdAt) {

    public static MaintenanceRecordResponse from(MaintenanceRecordEntity entity) {
        return new MaintenanceRecordResponse(
                entity.getId(),
                entity.getVehicle().getId(),
                entity.getServiceDate(),
                entity.getMaintenanceType(),
                entity.getCost(),
                entity.getVendor(),
                entity.getNotes(),
                entity.getCreatedAt());
    }
}
