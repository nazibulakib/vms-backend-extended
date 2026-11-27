package com.starkvms.vmsbackend.api.dto;

import com.starkvms.vmsbackend.domain.model.DocumentExpiryPolicy;
import com.starkvms.vmsbackend.domain.model.DocumentExpiryStatus;
import com.starkvms.vmsbackend.infrastructure.persistence.entity.VehicleDocumentEntity;

import java.time.Instant;
import java.time.LocalDate;

public record VehicleDocumentResponse(
        Long id,
        Long vehicleId,
        String documentType,
        String originalFilename,
        String contentType,
        long fileSize,
        LocalDate expiryDate,
        String expiryStatus,
        Long daysUntilExpiry,
        String notes,
        Instant uploadedAt) {

    public static VehicleDocumentResponse from(VehicleDocumentEntity entity,
                                                 DocumentExpiryPolicy policy,
                                                 LocalDate referenceDate) {
        DocumentExpiryStatus expiryStatus = policy.evaluate(entity.getExpiryDate(), referenceDate);
        Long daysUntilExpiry = policy.daysUntilExpiry(entity.getExpiryDate(), referenceDate);
        return new VehicleDocumentResponse(
                entity.getId(),
                entity.getVehicle().getId(),
                entity.getDocumentType(),
                entity.getOriginalFilename(),
                entity.getContentType(),
                entity.getFileSize(),
                entity.getExpiryDate(),
                expiryStatus.name(),
                daysUntilExpiry,
                entity.getNotes(),
                entity.getUploadedAt());
    }
}
