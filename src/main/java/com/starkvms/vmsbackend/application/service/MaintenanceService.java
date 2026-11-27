package com.starkvms.vmsbackend.application.service;

import com.starkvms.vmsbackend.api.dto.CreateMaintenanceRecordRequest;
import com.starkvms.vmsbackend.api.dto.MaintenanceHistoryResponse;
import com.starkvms.vmsbackend.api.dto.MaintenanceRecordResponse;
import com.starkvms.vmsbackend.infrastructure.persistence.entity.MaintenanceRecordEntity;
import com.starkvms.vmsbackend.infrastructure.persistence.entity.VehicleEntity;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.MaintenanceRecordRepository;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.VehicleRepository;
import com.starkvms.vmsbackend.shared.exception.ResourceNotFoundException;
import com.starkvms.vmsbackend.shared.exception.VehicleNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

@Service
@Transactional
public class MaintenanceService {

    private final VehicleRepository vehicleRepository;
    private final MaintenanceRecordRepository maintenanceRepository;

    public MaintenanceService(VehicleRepository vehicleRepository,
                              MaintenanceRecordRepository maintenanceRepository) {
        this.vehicleRepository = vehicleRepository;
        this.maintenanceRepository = maintenanceRepository;
    }

    @Transactional(readOnly = true)
    public MaintenanceHistoryResponse getHistory(Long vehicleId) {
        if (!vehicleRepository.existsById(vehicleId)) {
            throw new VehicleNotFoundException(vehicleId);
        }
        List<MaintenanceRecordEntity> entities =
                maintenanceRepository.findByVehicleIdOrderByServiceDateDescIdDesc(vehicleId);

        BigDecimal totalCost = entities.stream()
                .map(MaintenanceRecordEntity::getCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        LocalDate latestServiceDate = entities.isEmpty() ? null : entities.get(0).getServiceDate();

        List<MaintenanceRecordResponse> records = entities.stream()
                .map(MaintenanceRecordResponse::from)
                .toList();

        return new MaintenanceHistoryResponse(
                vehicleId,
                records.size(),
                totalCost,
                latestServiceDate,
                records);
    }

    public MaintenanceRecordResponse createRecord(Long vehicleId, CreateMaintenanceRecordRequest request) {
        VehicleEntity vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new VehicleNotFoundException(vehicleId));

        MaintenanceRecordEntity entity = new MaintenanceRecordEntity(
                vehicle,
                request.serviceDate(),
                request.maintenanceType().trim(),
                request.cost().setScale(2, RoundingMode.HALF_UP),
                request.vendor().trim(),
                trimToNull(request.notes()));

        return MaintenanceRecordResponse.from(maintenanceRepository.saveAndFlush(entity));
    }

    public void deleteRecord(Long vehicleId, Long recordId) {
        if (!vehicleRepository.existsById(vehicleId)) {
            throw new VehicleNotFoundException(vehicleId);
        }
        MaintenanceRecordEntity record = maintenanceRepository.findByIdAndVehicleId(recordId, vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Maintenance record with id " + recordId + " for vehicle " + vehicleId + " was not found."));
        maintenanceRepository.delete(record);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
