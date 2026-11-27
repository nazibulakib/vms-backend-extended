package com.starkvms.vmsbackend.domain.model;

import java.util.Locale;

public enum VehicleStatus {
    ACTIVE,
    INACTIVE,
    MAINTENANCE;

    public static VehicleStatus parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Status is required.");
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (VehicleStatus status : values()) {
            if (status.name().equals(normalized)) {
                return status;
            }
        }
        throw new IllegalArgumentException(
                "Invalid vehicle status '" + raw.trim() + "'. Allowed values: ACTIVE, INACTIVE, MAINTENANCE.");
    }
}
