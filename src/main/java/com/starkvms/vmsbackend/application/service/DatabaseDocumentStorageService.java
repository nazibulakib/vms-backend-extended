package com.starkvms.vmsbackend.application.service;

import com.starkvms.vmsbackend.infrastructure.persistence.entity.StoredDocumentContentEntity;
import com.starkvms.vmsbackend.infrastructure.persistence.repository.StoredDocumentContentRepository;
import com.starkvms.vmsbackend.shared.exception.ResourceNotFoundException;
import com.starkvms.vmsbackend.shared.exception.StorageException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

/**
 * Database-backed durable storage option suitable for ephemeral container platforms
 * (such as Render Free web services) where local disk does not persist across deploys.
 */
@Service
@Transactional
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "database")
public class DatabaseDocumentStorageService implements DocumentStorageService {

    private final StoredDocumentContentRepository contentRepository;

    public DatabaseDocumentStorageService(StoredDocumentContentRepository contentRepository) {
        this.contentRepository = contentRepository;
    }

    @Override
    public String store(Long vehicleId, String sanitizedFilename, InputStream content) {
        String safeName = sanitizedFilename.replaceAll("[^A-Za-z0-9._-]", "_");
        if (safeName.isBlank()) {
            safeName = "document";
        }
        String storageKey = "db/vehicle-" + vehicleId + "/" + UUID.randomUUID() + "-" + safeName;
        try {
            byte[] bytes = content.readAllBytes();
            contentRepository.saveAndFlush(new StoredDocumentContentEntity(storageKey, bytes));
            return storageKey;
        } catch (IOException exception) {
            throw new StorageException("Failed to read uploaded document content.", exception);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Resource load(String storageKey) {
        StoredDocumentContentEntity entity = contentRepository.findById(storageKey)
                .orElseThrow(() -> new ResourceNotFoundException("Document file was not found in storage."));
        return new ByteArrayResource(entity.getContent());
    }

    @Override
    public void delete(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        contentRepository.deleteById(storageKey);
    }
}
