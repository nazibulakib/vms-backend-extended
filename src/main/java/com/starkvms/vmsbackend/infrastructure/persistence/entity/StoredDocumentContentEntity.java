package com.starkvms.vmsbackend.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "stored_document_contents")
public class StoredDocumentContentEntity {

    @Id
    @Column(name = "storage_key", nullable = false, length = 500)
    private String storageKey;

    @JdbcTypeCode(SqlTypes.LONG32VARBINARY)
    @Column(name = "content", nullable = false)
    private byte[] content;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected StoredDocumentContentEntity() {
        // Required by JPA.
    }

    public StoredDocumentContentEntity(String storageKey, byte[] content) {
        this.storageKey = storageKey;
        this.content = content;
        this.createdAt = Instant.now();
    }

    public String getStorageKey() {
        return storageKey;
    }

    public byte[] getContent() {
        return content;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
