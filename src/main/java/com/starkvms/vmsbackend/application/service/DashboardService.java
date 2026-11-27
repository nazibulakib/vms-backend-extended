package com.starkvms.vmsbackend.application.service;

import com.starkvms.vmsbackend.api.dto.DashboardSummaryResponse;
import com.starkvms.vmsbackend.api.dto.DashboardSummaryResponse.AttentionDocumentItem;
import com.starkvms.vmsbackend.api.dto.DashboardSummaryResponse.BreakdownItem;
import com.starkvms.vmsbackend.api.dto.DashboardSummaryResponse.RecentMaintenanceItem;
import com.starkvms.vmsbackend.domain.model.DocumentExpiryPolicy;
import com.starkvms.vmsbackend.domain.model.DriverStatus;
import com.starkvms.vmsbackend.domain.model.VehicleStatus;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.DriverRepository;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.MaintenanceRecordRepository;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.VehicleDocumentRepository;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.VehicleRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    private final VehicleRepository vehicleRepository;
    private final DriverRepository driverRepository;
    private final VehicleDocumentRepository documentRepository;
    private final MaintenanceRecordRepository maintenanceRepository;
    private final DocumentExpiryPolicy expiryPolicy;

    public DashboardService(
            VehicleRepository vehicleRepository,
            DriverRepository driverRepository,
            VehicleDocumentRepository documentRepository,
            MaintenanceRecordRepository maintenanceRepository,
            DocumentExpiryPolicy expiryPolicy) {
        this.vehicleRepository = vehicleRepository;
        this.driverRepository = driverRepository;
        this.documentRepository = documentRepository;
        this.maintenanceRepository = maintenanceRepository;
        this.expiryPolicy = expiryPolicy;
    }

    public DashboardSummaryResponse getSummary() {
        LocalDate today = LocalDate.now();
        LocalDate soonThreshold = expiryPolicy.thresholdDate(today);
        LocalDate thirtyDaysAgo = today.minusDays(30);

        long totalVehicles = vehicleRepository.count();
        long activeVehicles = vehicleRepository.countByStatus(VehicleStatus.ACTIVE.name());
        long maintenanceVehicles = vehicleRepository.countByStatus(VehicleStatus.MAINTENANCE.name());
        long inactiveVehicles = vehicleRepository.countByStatus(VehicleStatus.INACTIVE.name());
        long assignedVehicles = vehicleRepository.countByDriverIsNotNull();
        long unassignedVehicles = Math.max(0, totalVehicles - assignedVehicles);

        long totalDrivers = driverRepository.count();
        long activeDrivers = driverRepository.countByStatus(DriverStatus.ACTIVE.name());
        long assignedDrivers = assignedVehicles;

        long expiredDocumentsCount = documentRepository.countByExpiryDateIsNotNullAndExpiryDateBefore(today);
        long expiringSoonDocumentsCount =
                documentRepository.countByExpiryDateIsNotNullAndExpiryDateBetween(today, soonThreshold);
        long vehiclesWithExpiredDocsCount =
                documentRepository.countDistinctVehiclesWithExpiredDocuments(today);
        long vehiclesWithExpiringSoonDocsCount =
                documentRepository.countDistinctVehiclesWithExpiringSoonDocuments(today, soonThreshold);

        long totalMaintenanceRecords = maintenanceRepository.count();
        BigDecimal totalMaintenanceCost = scaleMoney(maintenanceRepository.sumTotalCost());
        long maintenanceCountLast30Days = maintenanceRepository.countByServiceDateGreaterThanEqual(thirtyDaysAgo);
        BigDecimal maintenanceCostLast30Days = scaleMoney(maintenanceRepository.sumCostSince(thirtyDaysAgo));

        List<BreakdownItem> vehiclesByType = vehicleRepository.findTypeBreakdown().stream()
                .map(row -> new BreakdownItem((String) row[0], ((Number) row[1]).longValue()))
                .toList();
        List<BreakdownItem> vehiclesByCompany = vehicleRepository.findCompanyBreakdown().stream()
                .map(row -> new BreakdownItem((String) row[0], ((Number) row[1]).longValue()))
                .toList();

        List<AttentionDocumentItem> attentionDocuments = documentRepository
                .findAttentionDocuments(soonThreshold, PageRequest.of(0, 6))
                .stream()
                .map(doc -> new AttentionDocumentItem(
                        doc.getId(),
                        doc.getVehicle().getId(),
                        doc.getVehicle().getVehicleNumber(),
                        doc.getDocumentType(),
                        doc.getOriginalFilename(),
                        doc.getExpiryDate(),
                        expiryPolicy.evaluate(doc.getExpiryDate(), today).name(),
                        expiryPolicy.daysUntilExpiry(doc.getExpiryDate(), today)))
                .toList();

        List<RecentMaintenanceItem> recentMaintenance = maintenanceRepository
                .findRecentMaintenance(PageRequest.of(0, 5))
                .stream()
                .map(rec -> new RecentMaintenanceItem(
                        rec.getId(),
                        rec.getVehicle().getId(),
                        rec.getVehicle().getVehicleNumber(),
                        rec.getServiceDate(),
                        rec.getMaintenanceType(),
                        scaleMoney(rec.getCost()),
                        rec.getVendor()))
                .toList();

        return new DashboardSummaryResponse(
                totalVehicles,
                activeVehicles,
                maintenanceVehicles,
                inactiveVehicles,
                assignedVehicles,
                unassignedVehicles,
                totalDrivers,
                activeDrivers,
                assignedDrivers,
                expiryPolicy.getExpiringSoonDays(),
                expiredDocumentsCount,
                expiringSoonDocumentsCount,
                vehiclesWithExpiredDocsCount,
                vehiclesWithExpiringSoonDocsCount,
                totalMaintenanceRecords,
                totalMaintenanceCost,
                maintenanceCountLast30Days,
                maintenanceCostLast30Days,
                vehiclesByType,
                vehiclesByCompany,
                attentionDocuments,
                recentMaintenance);
    }

    private BigDecimal scaleMoney(BigDecimal value) {
        return value == null
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : value.setScale(2, RoundingMode.HALF_UP);
    }
}
