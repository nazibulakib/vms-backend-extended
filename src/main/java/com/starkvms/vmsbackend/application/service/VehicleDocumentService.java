package com.starkvms.vmsbackend.application.service;

import com.starkvms.vmsbackend.api.dto.VehicleDocumentListResponse;
import com.starkvms.vmsbackend.api.dto.VehicleDocumentResponse;
import com.starkvms.vmsbackend.domain.model.DocumentExpiryPolicy;
import com.starkvms.vmsbackend.domain.model.DocumentExpiryStatus;
import com.starkvms.vmsbackend.domain.model.DocumentType;
import com.starkvms.vmsbackend.infrastructure.persistence.entity.VehicleDocumentEntity;
import com.starkvms.vmsbackend.infrastructure.persistence.entity.VehicleEntity;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.VehicleDocumentRepository;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.VehicleRepository;
import com.starkvms.vmsbackend.shared.exception.BadRequestException;
import com.starkvms.vmsbackend.shared.exception.ResourceNotFoundException;
import com.starkvms.vmsbackend.shared.exception.VehicleNotFoundException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@Transactional
public class VehicleDocumentService {

    private static final Map<String, String> ALLOWED_EXTENSION_TO_MIME = Map.of(
            "pdf", "application/pdf",
            "png", "image/png",
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg",
            "webp", "image/webp");

    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
            "application/pdf",
            "image/png",
            "image/jpeg",
            "image/jpg",
            "image/webp");

    private final VehicleRepository vehicleRepository;
    private final VehicleDocumentRepository documentRepository;
    private final DocumentStorageService storageService;
    private final DocumentExpiryPolicy expiryPolicy;
    private final long maxFileSizeBytes;

    public VehicleDocumentService(
            VehicleRepository vehicleRepository,
            VehicleDocumentRepository documentRepository,
            DocumentStorageService storageService,
            DocumentExpiryPolicy expiryPolicy,
            @Value("${app.documents.max-file-size-bytes:10485760}") long maxFileSizeBytes) {
        this.vehicleRepository = vehicleRepository;
        this.documentRepository = documentRepository;
        this.storageService = storageService;
        this.expiryPolicy = expiryPolicy;
        this.maxFileSizeBytes = maxFileSizeBytes;
    }

    @Transactional(readOnly = true)
    public VehicleDocumentListResponse listDocuments(Long vehicleId) {
        ensureVehicleExists(vehicleId);
        LocalDate today = LocalDate.now();
        List<VehicleDocumentResponse> responses = documentRepository
                .findByVehicleIdOrderByUploadedAtDescIdDesc(vehicleId)
                .stream()
                .map(doc -> VehicleDocumentResponse.from(doc, expiryPolicy, today))
                .toList();

        long expired = responses.stream()
                .filter(d -> DocumentExpiryStatus.EXPIRED.name().equals(d.expiryStatus())).count();
        long expiringSoon = responses.stream()
                .filter(d -> DocumentExpiryStatus.EXPIRING_SOON.name().equals(d.expiryStatus())).count();
        long valid = responses.stream()
                .filter(d -> DocumentExpiryStatus.VALID.name().equals(d.expiryStatus())).count();
        long noExpiry = responses.stream()
                .filter(d -> DocumentExpiryStatus.NO_EXPIRY.name().equals(d.expiryStatus())).count();

        return new VehicleDocumentListResponse(
                vehicleId,
                expiryPolicy.getExpiringSoonDays(),
                expired,
                expiringSoon,
                valid,
                noExpiry,
                responses);
    }

    public VehicleDocumentResponse uploadDocument(
            Long vehicleId,
            MultipartFile file,
            String rawDocumentType,
            LocalDate expiryDate,
            String notes) {
        VehicleEntity vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new VehicleNotFoundException(vehicleId));
        DocumentType documentType = parseDocumentType(rawDocumentType);

        if (file == null || file.isEmpty()) {
            throw new BadRequestException("A non-empty file is required.");
        }
        if (file.getSize() > maxFileSizeBytes) {
            throw new BadRequestException(
                    "File size exceeds the maximum limit of " + (maxFileSizeBytes / (1024 * 1024)) + " MB.");
        }

        String sanitizedFilename = sanitizeFilename(file.getOriginalFilename());
        String resolvedContentType = validateAndResolveContentType(sanitizedFilename, file.getContentType());
        String normalizedNotes = trimToNull(notes);
        if (normalizedNotes != null && normalizedNotes.length() > 500) {
            throw new BadRequestException("Notes must be 500 characters or fewer.");
        }

        String storageKey;
        try (InputStream inputStream = file.getInputStream()) {
            storageKey = storageService.store(vehicleId, sanitizedFilename, inputStream);
        } catch (IOException exception) {
            throw new BadRequestException("Could not read uploaded file.");
        }

        try {
            VehicleDocumentEntity entity = new VehicleDocumentEntity(
                    vehicle,
                    documentType.name(),
                    sanitizedFilename,
                    resolvedContentType,
                    file.getSize(),
                    storageKey,
                    expiryDate,
                    normalizedNotes);
            VehicleDocumentEntity saved = documentRepository.saveAndFlush(entity);
            return VehicleDocumentResponse.from(saved, expiryPolicy, LocalDate.now());
        } catch (RuntimeException exception) {
            storageService.delete(storageKey);
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public DocumentDownload loadDocumentFile(Long vehicleId, Long documentId) {
        ensureVehicleExists(vehicleId);
        VehicleDocumentEntity document = documentRepository.findByIdAndVehicleId(documentId, vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Document with id " + documentId + " for vehicle " + vehicleId + " was not found."));
        Resource resource = storageService.load(document.getStorageKey());
        return new DocumentDownload(
                resource,
                document.getOriginalFilename(),
                document.getContentType(),
                document.getFileSize());
    }

    public void deleteDocument(Long vehicleId, Long documentId) {
        ensureVehicleExists(vehicleId);
        VehicleDocumentEntity document = documentRepository.findByIdAndVehicleId(documentId, vehicleId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Document with id " + documentId + " for vehicle " + vehicleId + " was not found."));
        String storageKey = document.getStorageKey();
        documentRepository.delete(document);
        documentRepository.flush();
        storageService.delete(storageKey);
    }

    private void ensureVehicleExists(Long vehicleId) {
        if (!vehicleRepository.existsById(vehicleId)) {
            throw new VehicleNotFoundException(vehicleId);
        }
    }

    private DocumentType parseDocumentType(String raw) {
        try {
            return DocumentType.parse(raw);
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException(exception.getMessage());
        }
    }

    private String sanitizeFilename(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            throw new BadRequestException("Filename is required.");
        }
        String baseName = Paths.get(originalFilename.replace('\\', '/')).getFileName().toString().trim();
        if (baseName.isBlank()) {
            throw new BadRequestException("Filename is required.");
        }
        if (baseName.length() > 255) {
            baseName = baseName.substring(baseName.length() - 255);
        }
        return baseName;
    }

    private String validateAndResolveContentType(String filename, String declaredContentType) {
        int dotIndex = filename.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == filename.length() - 1) {
            throw new BadRequestException(
                    "Unsupported file type. Allowed extensions: PDF, PNG, JPG, JPEG, WEBP.");
        }
        String ext = filename.substring(dotIndex + 1).toLowerCase(Locale.ROOT);
        String canonicalMime = ALLOWED_EXTENSION_TO_MIME.get(ext);
        if (canonicalMime == null) {
            throw new BadRequestException(
                    "Unsupported file type '." + ext + "'. Allowed types: PDF, PNG, JPG, JPEG, WEBP.");
        }

        if (declaredContentType != null && !declaredContentType.isBlank()) {
            String normalizedMime = declaredContentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
            if (!"application/octet-stream".equals(normalizedMime)
                    && !ALLOWED_MIME_TYPES.contains(normalizedMime)) {
                throw new BadRequestException(
                        "Unsupported content type '" + normalizedMime + "'. Allowed types: PDF, PNG, JPG, WEBP.");
            }
        }
        return canonicalMime;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public record DocumentDownload(
            Resource resource,
            String originalFilename,
            String contentType,
            long fileSize) {
    }
}
