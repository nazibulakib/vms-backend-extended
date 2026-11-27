package com.starkvms.vmsbackend.application.service;

import com.starkvms.vmsbackend.api.dto.CreateVehicleRequest;
import com.starkvms.vmsbackend.api.dto.PagedResponse;
import com.starkvms.vmsbackend.api.dto.UpdateVehicleStatusRequest;
import com.starkvms.vmsbackend.api.dto.VehicleResponse;
import com.starkvms.vmsbackend.domain.model.DocumentExpiryPolicy;
import com.starkvms.vmsbackend.domain.model.DocumentExpiryStatus;
import com.starkvms.vmsbackend.domain.model.DriverStatus;
import com.starkvms.vmsbackend.domain.model.VehicleExpiryStatus;
import com.starkvms.vmsbackend.domain.model.VehicleStatus;
import com.starkvms.vmsbackend.infrastructure.persistence.entity.DriverEntity;
import com.starkvms.vmsbackend.infrastructure.persistence.entity.VehicleDocumentEntity;
import com.starkvms.vmsbackend.infrastructure.persistence.entity.VehicleEntity;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.DriverRepository;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.MaintenanceRecordRepository;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.VehicleDocumentRepository;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.VehicleRepository;
import com.starkvms.vmsbackend.shared.exception.BadRequestException;
import com.starkvms.vmsbackend.shared.exception.ConflictException;
import com.starkvms.vmsbackend.shared.exception.DuplicateVehicleNumberException;
import com.starkvms.vmsbackend.shared.exception.ResourceNotFoundException;
import com.starkvms.vmsbackend.shared.exception.VehicleNotFoundException;
import jakarta.persistence.criteria.Fetch;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@Transactional
public class VehicleService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "vehicleNumber", "company", "type", "brand", "model", "status", "id");

    private final VehicleRepository vehicleRepository;
    private final DriverRepository driverRepository;
    private final VehicleDocumentRepository documentRepository;
    private final MaintenanceRecordRepository maintenanceRepository;
    private final DocumentStorageService storageService;
    private final DocumentExpiryPolicy expiryPolicy;

    public VehicleService(
            VehicleRepository vehicleRepository,
            DriverRepository driverRepository,
            VehicleDocumentRepository documentRepository,
            MaintenanceRecordRepository maintenanceRepository,
            DocumentStorageService storageService,
            DocumentExpiryPolicy expiryPolicy) {
        this.vehicleRepository = vehicleRepository;
        this.driverRepository = driverRepository;
        this.documentRepository = documentRepository;
        this.maintenanceRepository = maintenanceRepository;
        this.storageService = storageService;
        this.expiryPolicy = expiryPolicy;
    }

    public VehicleResponse registerVehicle(CreateVehicleRequest request) {
        String normalizedVehicleNumber = normalizeVehicleNumber(request.vehicleNumber());
        ensureVehicleNumberAvailable(normalizedVehicleNumber, null);
        VehicleStatus status = parseVehicleStatus(request.status());

        VehicleEntity vehicle = new VehicleEntity(
                normalizedVehicleNumber, clean(request.company()), clean(request.type()),
                clean(request.brand()), clean(request.model()), status.name());

        try {
            return VehicleResponse.from(vehicleRepository.saveAndFlush(vehicle));
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateVehicleNumberException(exception);
        }
    }

    @Transactional(readOnly = true)
    public PagedResponse<VehicleResponse> listVehicles(
            String search,
            String status,
            String expiryStatus,
            Long driverId,
            Boolean assigned,
            int page,
            int size,
            String sortBy,
            String sortDir) {
        if (page < 0) {
            throw new BadRequestException("Page index must be zero or greater.");
        }
        if (size < 1 || size > 100) {
            throw new BadRequestException("Page size must be between 1 and 100.");
        }
        String resolvedSortBy = (sortBy == null || sortBy.isBlank()) ? "vehicleNumber" : sortBy.trim();
        if (!ALLOWED_SORT_FIELDS.contains(resolvedSortBy)) {
            throw new BadRequestException(
                    "Invalid sort field '" + resolvedSortBy + "'. Allowed values: "
                            + String.join(", ", ALLOWED_SORT_FIELDS));
        }
        Sort.Direction direction = parseSortDirection(sortDir);
        VehicleStatus statusFilter = (status != null && !status.isBlank())
                ? parseVehicleStatus(status)
                : null;
        VehicleExpiryStatus expiryFilter = (expiryStatus != null && !expiryStatus.isBlank())
                ? parseVehicleExpiryStatus(expiryStatus)
                : null;

        Sort sort = Sort.by(direction, resolvedSortBy).and(Sort.by(Sort.Direction.ASC, "id"));
        Pageable pageable = PageRequest.of(page, size, sort);

        LocalDate today = LocalDate.now();
        LocalDate soonThreshold = expiryPolicy.thresholdDate(today);
        Specification<VehicleEntity> spec = buildSpecification(
                search, statusFilter, expiryFilter, driverId, assigned, today, soonThreshold);

        Page<VehicleEntity> resultPage = vehicleRepository.findAll(spec, pageable);
        List<VehicleResponse> enriched = enrichVehicles(resultPage.getContent(), today);

        return new PagedResponse<>(
                enriched,
                resultPage.getNumber(),
                resultPage.getSize(),
                resultPage.getTotalElements(),
                resultPage.getTotalPages(),
                resultPage.hasNext(),
                resultPage.hasPrevious(),
                resolvedSortBy,
                direction.name().toLowerCase(Locale.ROOT));
    }

    @Transactional(readOnly = true)
    public VehicleResponse getVehicle(Long id) {
        return enrichVehicle(findVehicle(id));
    }

    public VehicleResponse updateVehicle(Long id, CreateVehicleRequest request) {
        VehicleEntity vehicle = findVehicle(id);
        String normalizedVehicleNumber = normalizeVehicleNumber(request.vehicleNumber());
        ensureVehicleNumberAvailable(normalizedVehicleNumber, id);
        VehicleStatus status = parseVehicleStatus(request.status());

        vehicle.updateDetails(normalizedVehicleNumber, clean(request.company()),
                clean(request.type()), clean(request.brand()), clean(request.model()),
                status.name());

        try {
            VehicleEntity saved = vehicleRepository.saveAndFlush(vehicle);
            return enrichVehicle(saved);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateVehicleNumberException(exception);
        }
    }

    public VehicleResponse updateVehicleStatus(Long id, UpdateVehicleStatusRequest request) {
        VehicleEntity vehicle = findVehicle(id);
        VehicleStatus status = parseVehicleStatus(request.status());
        vehicle.updateDetails(
                vehicle.getVehicleNumber(),
                vehicle.getCompany(),
                vehicle.getType(),
                vehicle.getBrand(),
                vehicle.getModel(),
                status.name());
        return enrichVehicle(vehicleRepository.saveAndFlush(vehicle));
    }

    public VehicleResponse assignDriver(Long vehicleId, Long driverId) {
        VehicleEntity vehicle = findVehicle(vehicleId);
        DriverEntity driver = driverRepository.findById(driverId)
                .orElseThrow(() -> new ResourceNotFoundException("Driver with id " + driverId + " was not found."));

        if (!DriverStatus.ACTIVE.name().equals(driver.getStatus())) {
            throw new ConflictException("Inactive drivers cannot be assigned to a vehicle.");
        }

        vehicleRepository.findByDriverId(driverId).ifPresent(existingVehicle -> {
            if (!existingVehicle.getId().equals(vehicleId)) {
                throw new ConflictException(
                        "Driver " + driver.getFullName() + " is already assigned to vehicle "
                                + existingVehicle.getVehicleNumber() + ". Unassign them first before reassigning.");
            }
        });

        vehicle.assignDriver(driver);
        return enrichVehicle(vehicleRepository.saveAndFlush(vehicle));
    }

    public VehicleResponse unassignDriver(Long vehicleId) {
        VehicleEntity vehicle = findVehicle(vehicleId);
        vehicle.assignDriver(null);
        return enrichVehicle(vehicleRepository.saveAndFlush(vehicle));
    }

    public void deleteVehicle(Long id) {
        VehicleEntity vehicle = findVehicle(id);
        List<String> storageKeys = documentRepository.findByVehicleIdOrderByUploadedAtDescIdDesc(id)
                .stream()
                .map(VehicleDocumentEntity::getStorageKey)
                .toList();

        maintenanceRepository.deleteByVehicleId(id);
        documentRepository.deleteByVehicleId(id);
        vehicleRepository.delete(vehicle);
        vehicleRepository.flush();

        for (String key : storageKeys) {
            storageService.delete(key);
        }
    }

    private VehicleEntity findVehicle(Long id) {
        return vehicleRepository.findById(id)
                .orElseThrow(() -> new VehicleNotFoundException(id));
    }

    private VehicleResponse enrichVehicle(VehicleEntity vehicle) {
        return enrichVehicles(List.of(vehicle), LocalDate.now()).get(0);
    }

    private List<VehicleResponse> enrichVehicles(List<VehicleEntity> vehicles, LocalDate today) {
        if (vehicles.isEmpty()) {
            return List.of();
        }
        List<Long> vehicleIds = vehicles.stream().map(VehicleEntity::getId).toList();

        Map<Long, long[]> docStats = new HashMap<>();
        for (VehicleDocumentEntity doc : documentRepository.findByVehicleIdIn(vehicleIds)) {
            long[] counts = docStats.computeIfAbsent(doc.getVehicle().getId(), ignored -> new long[3]);
            counts[2]++; // total
            DocumentExpiryStatus eval = expiryPolicy.evaluate(doc.getExpiryDate(), today);
            if (eval == DocumentExpiryStatus.EXPIRED) {
                counts[0]++;
            } else if (eval == DocumentExpiryStatus.EXPIRING_SOON) {
                counts[1]++;
            }
        }

        Map<Long, long[]> maintCounts = new HashMap<>();
        Map<Long, BigDecimal> maintCosts = new HashMap<>();
        for (Object[] row : maintenanceRepository.summarizeByVehicleIds(vehicleIds)) {
            Long vid = ((Number) row[0]).longValue();
            long count = ((Number) row[1]).longValue();
            BigDecimal cost = row[2] instanceof BigDecimal bd
                    ? bd.setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.valueOf(((Number) row[2]).doubleValue()).setScale(2, RoundingMode.HALF_UP);
            maintCounts.put(vid, new long[]{count});
            maintCosts.put(vid, cost);
        }

        return vehicles.stream().map(vehicle -> {
            long[] dc = docStats.getOrDefault(vehicle.getId(), new long[]{0, 0, 0});
            VehicleExpiryStatus expiryStatus = expiryPolicy.aggregate(dc[0], dc[1], dc[2]);
            long mCount = maintCounts.containsKey(vehicle.getId()) ? maintCounts.get(vehicle.getId())[0] : 0;
            BigDecimal mCost = maintCosts.getOrDefault(vehicle.getId(), BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            return VehicleResponse.from(vehicle, expiryStatus, dc[0], dc[1], dc[2], mCount, mCost);
        }).toList();
    }

    @SuppressWarnings("unchecked")
    private Specification<VehicleEntity> buildSpecification(
            String search,
            VehicleStatus status,
            VehicleExpiryStatus expiryStatus,
            Long driverId,
            Boolean assigned,
            LocalDate today,
            LocalDate soonThreshold) {
        return (root, query, cb) -> {
            boolean isCountQuery = Long.class.equals(query.getResultType())
                    || long.class.equals(query.getResultType());
            Join<VehicleEntity, DriverEntity> driverJoin;
            if (isCountQuery) {
                driverJoin = root.join("driver", JoinType.LEFT);
            } else {
                Fetch<VehicleEntity, DriverEntity> driverFetch = root.fetch("driver", JoinType.LEFT);
                driverJoin = (Join<VehicleEntity, DriverEntity>) driverFetch;
            }

            List<Predicate> predicates = new ArrayList<>();

            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("vehicleNumber")), pattern),
                        cb.like(cb.lower(root.get("company")), pattern),
                        cb.like(cb.lower(root.get("type")), pattern),
                        cb.like(cb.lower(root.get("brand")), pattern),
                        cb.like(cb.lower(root.get("model")), pattern),
                        cb.like(cb.lower(driverJoin.get("fullName")), pattern),
                        cb.like(cb.lower(driverJoin.get("licenseNumber")), pattern)));
            }

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status.name()));
            }

            if (driverId != null) {
                predicates.add(cb.equal(driverJoin.get("id"), driverId));
            }

            if (assigned != null) {
                predicates.add(assigned
                        ? cb.isNotNull(root.get("driver"))
                        : cb.isNull(root.get("driver")));
            }

            if (expiryStatus != null) {
                Subquery<Long> expiredSub = query.subquery(Long.class);
                Root<VehicleDocumentEntity> expiredDoc = expiredSub.from(VehicleDocumentEntity.class);
                expiredSub.select(expiredDoc.get("id"));
                expiredSub.where(
                        cb.equal(expiredDoc.get("vehicle"), root),
                        cb.isNotNull(expiredDoc.get("expiryDate")),
                        cb.lessThan(expiredDoc.get("expiryDate"), today));

                Subquery<Long> soonSub = query.subquery(Long.class);
                Root<VehicleDocumentEntity> soonDoc = soonSub.from(VehicleDocumentEntity.class);
                soonSub.select(soonDoc.get("id"));
                soonSub.where(
                        cb.equal(soonDoc.get("vehicle"), root),
                        cb.isNotNull(soonDoc.get("expiryDate")),
                        cb.greaterThanOrEqualTo(soonDoc.get("expiryDate"), today),
                        cb.lessThanOrEqualTo(soonDoc.get("expiryDate"), soonThreshold));

                Subquery<Long> anyDocSub = query.subquery(Long.class);
                Root<VehicleDocumentEntity> anyDoc = anyDocSub.from(VehicleDocumentEntity.class);
                anyDocSub.select(anyDoc.get("id"));
                anyDocSub.where(cb.equal(anyDoc.get("vehicle"), root));

                switch (expiryStatus) {
                    case EXPIRED -> predicates.add(cb.exists(expiredSub));
                    case EXPIRING_SOON -> predicates.add(cb.and(
                            cb.not(cb.exists(expiredSub)),
                            cb.exists(soonSub)));
                    case VALID -> predicates.add(cb.and(
                            cb.exists(anyDocSub),
                            cb.not(cb.exists(expiredSub)),
                            cb.not(cb.exists(soonSub))));
                    case NONE -> predicates.add(cb.not(cb.exists(anyDocSub)));
                }
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private void ensureVehicleNumberAvailable(String vehicleNumber, Long currentId) {
        boolean exists = currentId == null
                ? vehicleRepository.existsByVehicleNumber(vehicleNumber)
                : vehicleRepository.existsByVehicleNumberAndIdNot(vehicleNumber, currentId);
        if (exists) {
            throw new DuplicateVehicleNumberException();
        }
    }

    private VehicleStatus parseVehicleStatus(String raw) {
        try {
            return VehicleStatus.parse(raw);
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException(exception.getMessage());
        }
    }

    private VehicleExpiryStatus parseVehicleExpiryStatus(String raw) {
        try {
            return VehicleExpiryStatus.parse(raw);
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException(exception.getMessage());
        }
    }

    private Sort.Direction parseSortDirection(String sortDir) {
        if (sortDir == null || sortDir.isBlank()) {
            return Sort.Direction.ASC;
        }
        String normalized = sortDir.trim().toUpperCase(Locale.ROOT);
        if ("ASC".equals(normalized)) {
            return Sort.Direction.ASC;
        }
        if ("DESC".equals(normalized)) {
            return Sort.Direction.DESC;
        }
        throw new BadRequestException("Invalid sortDir '" + sortDir + "'. Allowed values: asc, desc.");
    }

    private String clean(String value) {
        return value.trim();
    }

    private String normalizeVehicleNumber(String vehicleNumber) {
        return vehicleNumber.trim().toUpperCase(Locale.ROOT);
    }
}
