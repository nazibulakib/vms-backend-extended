package com.starkvms.vmsbackend.api.dto;

import com.starkvms.vmsbackend.infrastructure.persistence.entity.DriverEntity;
import com.starkvms.vmsbackend.infrastructure.persistence.entity.VehicleEntity;

import java.time.Instant;
import java.time.LocalDate;

public record DriverResponse(
        Long id,
        String fullName,
        String phone,
        String licenseNumber,
        LocalDate licenseExpiryDate,
        String status,
        String notes,
        AssignedVehicleSummary assignedVehicle,
        Instant createdAt,
        Instant updatedAt) {

    public static DriverResponse from(DriverEntity driver, VehicleEntity assignedVehicle) {
        return new DriverResponse(
                driver.getId(),
                driver.getFullName(),
                driver.getPhone(),
                driver.getLicenseNumber(),
                driver.getLicenseExpiryDate(),
                driver.getStatus(),
                driver.getNotes(),
                AssignedVehicleSummary.from(assignedVehicle),
                driver.getCreatedAt(),
                driver.getUpdatedAt());
    }
}
