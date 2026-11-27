package com.starkvms.vmsbackend.domain.model;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Single configurable source of truth for document expiry classification.
 */
@Component
public class DocumentExpiryPolicy {

    private final int expiringSoonDays;

    public DocumentExpiryPolicy(
            @Value("${app.documents.expiring-soon-days:30}") int expiringSoonDays) {
        if (expiringSoonDays < 0) {
            throw new IllegalArgumentException("app.documents.expiring-soon-days must be zero or greater.");
        }
        this.expiringSoonDays = expiringSoonDays;
    }

    public int getExpiringSoonDays() {
        return expiringSoonDays;
    }

    public LocalDate thresholdDate(LocalDate referenceDate) {
        return referenceDate.plusDays(expiringSoonDays);
    }

    public DocumentExpiryStatus evaluate(LocalDate expiryDate, LocalDate referenceDate) {
        if (expiryDate == null) {
            return DocumentExpiryStatus.NO_EXPIRY;
        }
        if (expiryDate.isBefore(referenceDate)) {
            return DocumentExpiryStatus.EXPIRED;
        }
        if (!expiryDate.isAfter(thresholdDate(referenceDate))) {
            return DocumentExpiryStatus.EXPIRING_SOON;
        }
        return DocumentExpiryStatus.VALID;
    }

    public Long daysUntilExpiry(LocalDate expiryDate, LocalDate referenceDate) {
        if (expiryDate == null) {
            return null;
        }
        return ChronoUnit.DAYS.between(referenceDate, expiryDate);
    }

    public VehicleExpiryStatus aggregate(long expiredCount, long expiringSoonCount, long totalDocumentsCount) {
        if (expiredCount > 0) {
            return VehicleExpiryStatus.EXPIRED;
        }
        if (expiringSoonCount > 0) {
            return VehicleExpiryStatus.EXPIRING_SOON;
        }
        if (totalDocumentsCount > 0) {
            return VehicleExpiryStatus.VALID;
        }
        return VehicleExpiryStatus.NONE;
    }
}
