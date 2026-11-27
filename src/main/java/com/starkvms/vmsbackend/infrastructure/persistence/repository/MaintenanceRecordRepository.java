package com.starkvms.vmsbackend.infrastructure.persistence.repository;

import com.starkvms.vmsbackend.infrastructure.persistence.entity.MaintenanceRecordEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MaintenanceRecordRepository extends JpaRepository<MaintenanceRecordEntity, Long> {

    List<MaintenanceRecordEntity> findByVehicleIdOrderByServiceDateDescIdDesc(Long vehicleId);

    Optional<MaintenanceRecordEntity> findByIdAndVehicleId(Long id, Long vehicleId);

    void deleteByVehicleId(Long vehicleId);

    @Query("SELECT m.vehicle.id, COUNT(m), COALESCE(SUM(m.cost), 0) " +
            "FROM MaintenanceRecordEntity m WHERE m.vehicle.id IN :vehicleIds GROUP BY m.vehicle.id")
    List<Object[]> summarizeByVehicleIds(@Param("vehicleIds") Collection<Long> vehicleIds);

    @Query("SELECT COALESCE(SUM(m.cost), 0) FROM MaintenanceRecordEntity m")
    BigDecimal sumTotalCost();

    long countByServiceDateGreaterThanEqual(LocalDate since);

    @Query("SELECT COALESCE(SUM(m.cost), 0) FROM MaintenanceRecordEntity m WHERE m.serviceDate >= :since")
    BigDecimal sumCostSince(@Param("since") LocalDate since);

    @Query("SELECT m FROM MaintenanceRecordEntity m JOIN FETCH m.vehicle ORDER BY m.serviceDate DESC, m.id DESC")
    List<MaintenanceRecordEntity> findRecentMaintenance(Pageable pageable);
}
