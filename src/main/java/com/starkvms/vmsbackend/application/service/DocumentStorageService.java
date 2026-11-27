package com.starkvms.vmsbackend.application.service;

import org.springframework.core.io.Resource;

import java.io.InputStream;

/**
 * Abstraction for document binary storage so local filesystem storage can be swapped
 * for a durable cloud object store (e.g., S3 or GCS) without changing callers.
 */
public interface DocumentStorageService {

    String store(Long vehicleId, String sanitizedFilename, InputStream content);

    Resource load(String storageKey);

    void delete(String storageKey);
}
