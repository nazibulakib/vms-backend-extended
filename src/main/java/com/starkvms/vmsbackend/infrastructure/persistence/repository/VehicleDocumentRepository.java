package com.starkvms.vmsbackend.infrastructure.persistence.repository;

import com.starkvms.vmsbackend.infrastructure.persistence.entity.VehicleDocumentEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface VehicleDocumentRepository extends JpaRepository<VehicleDocumentEntity, Long> {

    List<VehicleDocumentEntity> findByVehicleIdOrderByUploadedAtDescIdDesc(Long vehicleId);

    Optional<VehicleDocumentEntity> findByIdAndVehicleId(Long id, Long vehicleId);

    List<VehicleDocumentEntity> findByVehicleIdIn(Collection<Long> vehicleIds);

    void deleteByVehicleId(Long vehicleId);

    long countByExpiryDateIsNotNullAndExpiryDateBefore(LocalDate today);

    long countByExpiryDateIsNotNullAndExpiryDateBetween(LocalDate start, LocalDate end);

    @Query("SELECT COUNT(DISTINCT d.vehicle.id) FROM VehicleDocumentEntity d " +
            "WHERE d.expiryDate IS NOT NULL AND d.expiryDate < :today")
    long countDistinctVehiclesWithExpiredDocuments(@Param("today") LocalDate today);

    @Query("SELECT COUNT(DISTINCT d.vehicle.id) FROM VehicleDocumentEntity d " +
            "WHERE d.expiryDate IS NOT NULL AND d.expiryDate >= :today AND d.expiryDate <= :threshold " +
            "AND NOT EXISTS (SELECT 1 FROM VehicleDocumentEntity e " +
            "WHERE e.vehicle = d.vehicle AND e.expiryDate IS NOT NULL AND e.expiryDate < :today)")
    long countDistinctVehiclesWithExpiringSoonDocuments(@Param("today") LocalDate today,
                                                        @Param("threshold") LocalDate threshold);

    @Query("SELECT d FROM VehicleDocumentEntity d JOIN FETCH d.vehicle " +
            "WHERE d.expiryDate IS NOT NULL AND d.expiryDate <= :threshold " +
            "ORDER BY d.expiryDate ASC, d.id ASC")
    List<VehicleDocumentEntity> findAttentionDocuments(@Param("threshold") LocalDate threshold, Pageable pageable);
}
