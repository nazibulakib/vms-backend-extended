package com.starkvms.vmsbackend.api.dto;

import java.util.List;

public record VehicleDocumentListResponse(
        Long vehicleId,
        int expiringSoonDays,
        long expiredCount,
        long expiringSoonCount,
        long validCount,
        long noExpiryCount,
        List<VehicleDocumentResponse> documents) {
}
