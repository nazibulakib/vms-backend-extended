package com.starkvms.vmsbackend.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record DashboardSummaryResponse(
        long totalVehicles,
        long activeVehicles,
        long maintenanceVehicles,
        long inactiveVehicles,
        long assignedVehicles,
        long unassignedVehicles,
        long totalDrivers,
        long activeDrivers,
        long assignedDrivers,
        int expiringSoonDays,
        long expiredDocumentsCount,
        long expiringSoonDocumentsCount,
        long vehiclesWithExpiredDocsCount,
        long vehiclesWithExpiringSoonDocsCount,
        long totalMaintenanceRecords,
        BigDecimal totalMaintenanceCost,
        long maintenanceCountLast30Days,
        BigDecimal maintenanceCostLast30Days,
        List<BreakdownItem> vehiclesByType,
        List<BreakdownItem> vehiclesByCompany,
        List<AttentionDocumentItem> attentionDocuments,
        List<RecentMaintenanceItem> recentMaintenance) {

    public record BreakdownItem(String label, long count) {
    }

    public record AttentionDocumentItem(
            Long documentId,
            Long vehicleId,
            String vehicleNumber,
            String documentType,
            String originalFilename,
            LocalDate expiryDate,
            String expiryStatus,
            Long daysUntilExpiry) {
    }

    public record RecentMaintenanceItem(
            Long id,
            Long vehicleId,
            String vehicleNumber,
            LocalDate serviceDate,
            String maintenanceType,
            BigDecimal cost,
            String vendor) {
    }
}
