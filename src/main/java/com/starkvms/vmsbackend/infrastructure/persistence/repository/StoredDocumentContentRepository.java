package com.starkvms.vmsbackend.infrastructure.persistence.repository;

import com.starkvms.vmsbackend.infrastructure.persistence.entity.StoredDocumentContentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StoredDocumentContentRepository extends JpaRepository<StoredDocumentContentEntity, String> {
}
