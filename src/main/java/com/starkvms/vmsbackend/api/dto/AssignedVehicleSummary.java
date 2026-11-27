package com.starkvms.vmsbackend.api.dto;

import com.starkvms.vmsbackend.infrastructure.persistence.entity.VehicleEntity;

public record AssignedVehicleSummary(
        Long id,
        String vehicleNumber,
        String brand,
        String model,
        String status) {

    public static AssignedVehicleSummary from(VehicleEntity vehicle) {
        if (vehicle == null) {
            return null;
        }
        return new AssignedVehicleSummary(
                vehicle.getId(),
                vehicle.getVehicleNumber(),
                vehicle.getBrand(),
                vehicle.getModel(),
                vehicle.getStatus());
    }
}
