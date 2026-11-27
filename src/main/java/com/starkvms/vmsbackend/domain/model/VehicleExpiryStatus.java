package com.starkvms.vmsbackend.domain.model;

import java.util.Locale;

public enum VehicleExpiryStatus {
    EXPIRED,
    EXPIRING_SOON,
    VALID,
    NONE;

    public static VehicleExpiryStatus parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Expiry status filter is required.");
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (VehicleExpiryStatus status : values()) {
            if (status.name().equals(normalized)) {
                return status;
            }
        }
        throw new IllegalArgumentException(
                "Invalid expiryStatus '" + raw.trim()
                        + "'. Allowed values: EXPIRED, EXPIRING_SOON, VALID, NONE.");
    }
}
