package com.starkvms.vmsbackend.infrastructure.persistence.repository;

import com.starkvms.vmsbackend.infrastructure.persistence.entity.VehicleEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface VehicleRepository extends JpaRepository<VehicleEntity, Long>, JpaSpecificationExecutor<VehicleEntity> {

    boolean existsByVehicleNumber(String vehicleNumber);

    boolean existsByVehicleNumberAndIdNot(String vehicleNumber, Long id);

    Optional<VehicleEntity> findByDriverId(Long driverId);

    List<VehicleEntity> findByDriverIdIn(Collection<Long> driverIds);

    long countByStatus(String status);

    long countByDriverIsNotNull();

    @Query("SELECT v.type, COUNT(v) FROM VehicleEntity v GROUP BY v.type ORDER BY COUNT(v) DESC, v.type ASC")
    List<Object[]> findTypeBreakdown();

    @Query("SELECT v.company, COUNT(v) FROM VehicleEntity v GROUP BY v.company ORDER BY COUNT(v) DESC, v.company ASC")
    List<Object[]> findCompanyBreakdown();
}
