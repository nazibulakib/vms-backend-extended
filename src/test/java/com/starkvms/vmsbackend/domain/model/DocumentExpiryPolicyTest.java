package com.starkvms.vmsbackend.domain.model;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class DocumentExpiryPolicyTest {

    @Test
    void classifiesExpiredExpiringSoonValidAndNoExpiry() {
        DocumentExpiryPolicy policy = new DocumentExpiryPolicy(30);
        LocalDate today = LocalDate.of(2026, 11, 27);

        assertEquals(DocumentExpiryStatus.NO_EXPIRY, policy.evaluate(null, today));
        assertNull(policy.daysUntilExpiry(null, today));

        assertEquals(DocumentExpiryStatus.EXPIRED, policy.evaluate(today.minusDays(1), today));
        assertEquals(-1L, policy.daysUntilExpiry(today.minusDays(1), today));

        assertEquals(DocumentExpiryStatus.EXPIRING_SOON, policy.evaluate(today, today));
        assertEquals(DocumentExpiryStatus.EXPIRING_SOON, policy.evaluate(today.plusDays(30), today));
        assertEquals(30L, policy.daysUntilExpiry(today.plusDays(30), today));

        assertEquals(DocumentExpiryStatus.VALID, policy.evaluate(today.plusDays(31), today));
    }

    @Test
    void aggregatesVehicleExpiryStatusWithHighestSeverity() {
        DocumentExpiryPolicy policy = new DocumentExpiryPolicy(14);

        assertEquals(VehicleExpiryStatus.NONE, policy.aggregate(0, 0, 0));
        assertEquals(VehicleExpiryStatus.VALID, policy.aggregate(0, 0, 2));
        assertEquals(VehicleExpiryStatus.EXPIRING_SOON, policy.aggregate(0, 1, 2));
        assertEquals(VehicleExpiryStatus.EXPIRED, policy.aggregate(1, 2, 3));
    }
}
