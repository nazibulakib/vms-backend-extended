package com.starkvms.vmsbackend.application.service;

import com.starkvms.vmsbackend.shared.exception.ResourceNotFoundException;
import com.starkvms.vmsbackend.shared.exception.StorageException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@Service
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "local", matchIfMissing = true)
public class LocalDocumentStorageService implements DocumentStorageService {

    private final Path rootDirectory;

    public LocalDocumentStorageService(
            @Value("${app.storage.local-dir:./storage/vehicle-documents}") String localDir) {
        this.rootDirectory = Paths.get(localDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.rootDirectory);
        } catch (IOException exception) {
            throw new StorageException("Could not initialize local document storage directory.", exception);
        }
    }

    @Override
    public String store(Long vehicleId, String sanitizedFilename, InputStream content) {
        String safeName = sanitizedFilename.replaceAll("[^A-Za-z0-9._-]", "_");
        if (safeName.isBlank()) {
            safeName = "document";
        }
        String storageKey = "vehicle-" + vehicleId + "/" + UUID.randomUUID() + "-" + safeName;
        Path targetPath = resolveSafePath(storageKey);

        try {
            Files.createDirectories(targetPath.getParent());
            Files.copy(content, targetPath, StandardCopyOption.REPLACE_EXISTING);
            return storageKey;
        } catch (IOException exception) {
            throw new StorageException("Failed to store uploaded document.", exception);
        }
    }

    @Override
    public Resource load(String storageKey) {
        Path filePath = resolveSafePath(storageKey);
        if (!Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            throw new ResourceNotFoundException("Document file was not found in storage.");
        }
        try {
            Resource resource = new UrlResource(filePath.toUri());
            if (!resource.exists() || !resource.isReadable()) {
                throw new ResourceNotFoundException("Document file could not be read.");
            }
            return resource;
        } catch (MalformedURLException exception) {
            throw new StorageException("Invalid stored document location.", exception);
        }
    }

    @Override
    public void delete(String storageKey) {
        if (storageKey == null || storageKey.isBlank()) {
            return;
        }
        Path filePath = resolveSafePath(storageKey);
        try {
            Files.deleteIfExists(filePath);
        } catch (IOException exception) {
            throw new StorageException("Failed to remove stored document file.", exception);
        }
    }

    private Path resolveSafePath(String storageKey) {
        Path resolved = rootDirectory.resolve(storageKey).normalize();
        if (!resolved.startsWith(rootDirectory)) {
            throw new StorageException("Invalid document storage path.");
        }
        return resolved;
    }
}
