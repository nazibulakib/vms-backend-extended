package com.starkvms.vmsbackend.api.dto;

import com.starkvms.vmsbackend.infrastructure.persistence.entity.DriverEntity;

public record AssignedDriverSummary(
        Long id,
        String fullName,
        String phone,
        String licenseNumber,
        String status) {

    public static AssignedDriverSummary from(DriverEntity driver) {
        if (driver == null) {
            return null;
        }
        return new AssignedDriverSummary(
                driver.getId(),
                driver.getFullName(),
                driver.getPhone(),
                driver.getLicenseNumber(),
                driver.getStatus());
    }
}
