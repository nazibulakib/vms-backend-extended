package com.starkvms.vmsbackend.domain.model;

import java.util.Locale;

public enum DriverStatus {
    ACTIVE,
    INACTIVE;

    public static DriverStatus parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Driver status is required.");
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (DriverStatus status : values()) {
            if (status.name().equals(normalized)) {
                return status;
            }
        }
        throw new IllegalArgumentException(
                "Invalid driver status '" + raw.trim() + "'. Allowed values: ACTIVE, INACTIVE.");
    }
}
