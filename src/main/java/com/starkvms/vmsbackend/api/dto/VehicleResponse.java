package com.starkvms.vmsbackend.api.dto;

import com.starkvms.vmsbackend.domain.model.VehicleExpiryStatus;
import com.starkvms.vmsbackend.infrastructure.persistence.entity.VehicleEntity;

import java.math.BigDecimal;

public record VehicleResponse(
        Long id,
        String vehicleNumber,
        String company,
        String type,
        String brand,
        String model,
        String status,
        AssignedDriverSummary driver,
        String expiryStatus,
        long expiredDocumentsCount,
        long expiringSoonDocumentsCount,
        long totalDocumentsCount,
        long maintenanceCount,
        BigDecimal totalMaintenanceCost) {

    public static VehicleResponse from(VehicleEntity vehicle) {
        return from(vehicle, VehicleExpiryStatus.NONE, 0, 0, 0, 0, BigDecimal.ZERO);
    }

    public static VehicleResponse from(
            VehicleEntity vehicle,
            VehicleExpiryStatus expiryStatus,
            long expiredDocumentsCount,
            long expiringSoonDocumentsCount,
            long totalDocumentsCount,
            long maintenanceCount,
            BigDecimal totalMaintenanceCost) {
        return new VehicleResponse(
                vehicle.getId(),
                vehicle.getVehicleNumber(),
                vehicle.getCompany(),
                vehicle.getType(),
                vehicle.getBrand(),
                vehicle.getModel(),
                vehicle.getStatus(),
                AssignedDriverSummary.from(vehicle.getDriver()),
                expiryStatus.name(),
                expiredDocumentsCount,
                expiringSoonDocumentsCount,
                totalDocumentsCount,
                maintenanceCount,
                totalMaintenanceCost != null ? totalMaintenanceCost : BigDecimal.ZERO);
    }
}
