package com.starkvms.vmsbackend.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record MaintenanceHistoryResponse(
        Long vehicleId,
        long totalRecords,
        BigDecimal totalCost,
        LocalDate latestServiceDate,
        List<MaintenanceRecordResponse> records) {
}
