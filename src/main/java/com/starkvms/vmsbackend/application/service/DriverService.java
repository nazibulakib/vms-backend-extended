package com.starkvms.vmsbackend.application.service;

import com.starkvms.vmsbackend.api.dto.DriverRequest;
import com.starkvms.vmsbackend.api.dto.DriverResponse;
import com.starkvms.vmsbackend.api.dto.PagedResponse;
import com.starkvms.vmsbackend.domain.model.DriverStatus;
import com.starkvms.vmsbackend.infrastructure.persistence.entity.DriverEntity;
import com.starkvms.vmsbackend.infrastructure.persistence.entity.VehicleEntity;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.DriverRepository;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.VehicleRepository;
import com.starkvms.vmsbackend.shared.exception.BadRequestException;
import com.starkvms.vmsbackend.shared.exception.ConflictException;
import com.starkvms.vmsbackend.shared.exception.ResourceNotFoundException;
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

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class DriverService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "fullName", "licenseNumber", "status", "licenseExpiryDate", "id");

    private final DriverRepository driverRepository;
    private final VehicleRepository vehicleRepository;

    public DriverService(DriverRepository driverRepository, VehicleRepository vehicleRepository) {
        this.driverRepository = driverRepository;
        this.vehicleRepository = vehicleRepository;
    }

    @Transactional(readOnly = true)
    public PagedResponse<DriverResponse> listDrivers(
            String search,
            String status,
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
        String resolvedSortBy = (sortBy == null || sortBy.isBlank()) ? "fullName" : sortBy.trim();
        if (!ALLOWED_SORT_FIELDS.contains(resolvedSortBy)) {
            throw new BadRequestException(
                    "Invalid sort field '" + resolvedSortBy + "'. Allowed values: "
                            + String.join(", ", ALLOWED_SORT_FIELDS));
        }
        Sort.Direction direction = parseSortDirection(sortDir);
        DriverStatus statusFilter = (status != null && !status.isBlank())
                ? parseDriverStatus(status)
                : null;

        Sort sort = Sort.by(direction, resolvedSortBy).and(Sort.by(Sort.Direction.ASC, "id"));
        Pageable pageable = PageRequest.of(page, size, sort);

        Specification<DriverEntity> spec = buildSpecification(search, statusFilter, assigned);
        Page<DriverEntity> driverPage = driverRepository.findAll(spec, pageable);

        List<Long> driverIds = driverPage.getContent().stream().map(DriverEntity::getId).toList();
        Map<Long, VehicleEntity> assignedVehicles = driverIds.isEmpty()
                ? Map.of()
                : vehicleRepository.findByDriverIdIn(driverIds).stream()
                        .collect(Collectors.toMap(v -> v.getDriver().getId(), Function.identity()));

        List<DriverResponse> items = driverPage.getContent().stream()
                .map(driver -> DriverResponse.from(driver, assignedVehicles.get(driver.getId())))
                .toList();

        return new PagedResponse<>(
                items,
                driverPage.getNumber(),
                driverPage.getSize(),
                driverPage.getTotalElements(),
                driverPage.getTotalPages(),
                driverPage.hasNext(),
                driverPage.hasPrevious(),
                resolvedSortBy,
                direction.name().toLowerCase(Locale.ROOT));
    }

    public DriverResponse createDriver(DriverRequest request) {
        String normalizedLicense = normalizeLicenseNumber(request.licenseNumber());
        ensureLicenseNumberAvailable(normalizedLicense, null);
        DriverStatus status = parseDriverStatus(request.status());

        DriverEntity driver = new DriverEntity(
                request.fullName().trim(),
                request.phone().trim(),
                normalizedLicense,
                request.licenseExpiryDate(),
                status.name(),
                trimToNull(request.notes()));

        try {
            DriverEntity saved = driverRepository.saveAndFlush(driver);
            return DriverResponse.from(saved, null);
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException("A driver with this license number already exists.", exception);
        }
    }

    @Transactional(readOnly = true)
    public DriverResponse getDriver(Long id) {
        DriverEntity driver = findDriver(id);
        VehicleEntity assignedVehicle = vehicleRepository.findByDriverId(id).orElse(null);
        return DriverResponse.from(driver, assignedVehicle);
    }

    public DriverResponse updateDriver(Long id, DriverRequest request) {
        DriverEntity driver = findDriver(id);
        String normalizedLicense = normalizeLicenseNumber(request.licenseNumber());
        ensureLicenseNumberAvailable(normalizedLicense, id);
        DriverStatus newStatus = parseDriverStatus(request.status());

        VehicleEntity assignedVehicle = vehicleRepository.findByDriverId(id).orElse(null);
        if (newStatus == DriverStatus.INACTIVE && assignedVehicle != null) {
            throw new ConflictException(
                    "Cannot set driver to INACTIVE while assigned to vehicle "
                            + assignedVehicle.getVehicleNumber() + ". Unassign the driver first.");
        }

        driver.updateDetails(
                request.fullName().trim(),
                request.phone().trim(),
                normalizedLicense,
                request.licenseExpiryDate(),
                newStatus.name(),
                trimToNull(request.notes()));

        try {
            DriverEntity saved = driverRepository.saveAndFlush(driver);
            return DriverResponse.from(saved, assignedVehicle);
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException("A driver with this license number already exists.", exception);
        }
    }

    public void deleteDriver(Long id) {
        DriverEntity driver = findDriver(id);
        vehicleRepository.findByDriverId(id).ifPresent(vehicle -> {
            throw new ConflictException(
                    "Cannot delete driver because they are currently assigned to vehicle "
                            + vehicle.getVehicleNumber() + ". Unassign the driver first.");
        });
        driverRepository.delete(driver);
    }

    public DriverEntity findDriver(Long id) {
        return driverRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Driver with id " + id + " was not found."));
    }

    private void ensureLicenseNumberAvailable(String licenseNumber, Long currentId) {
        boolean exists = currentId == null
                ? driverRepository.existsByLicenseNumber(licenseNumber)
                : driverRepository.existsByLicenseNumberAndIdNot(licenseNumber, currentId);
        if (exists) {
            throw new ConflictException("A driver with this license number already exists.");
        }
    }

    private Specification<DriverEntity> buildSpecification(String search, DriverStatus status, Boolean assigned) {
        return (root, query, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("fullName")), pattern),
                        cb.like(cb.lower(root.get("licenseNumber")), pattern),
                        cb.like(cb.lower(root.get("phone")), pattern)));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status.name()));
            }
            if (assigned != null) {
                Subquery<Long> assignedSubquery = query.subquery(Long.class);
                Root<VehicleEntity> vehicleRoot = assignedSubquery.from(VehicleEntity.class);
                assignedSubquery.select(vehicleRoot.get("id"));
                assignedSubquery.where(cb.equal(vehicleRoot.get("driver"), root));
                if (assigned) {
                    predicates.add(cb.exists(assignedSubquery));
                } else {
                    predicates.add(cb.not(cb.exists(assignedSubquery)));
                }
            }
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
    }

    private DriverStatus parseDriverStatus(String raw) {
        try {
            return DriverStatus.parse(raw);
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

    private String normalizeLicenseNumber(String licenseNumber) {
        return licenseNumber.trim().toUpperCase(Locale.ROOT);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
