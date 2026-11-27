package com.starkvms.vmsbackend.domain.model;

import java.util.Locale;

public enum DocumentType {
    REGISTRATION,
    TAX_TOKEN,
    INSURANCE,
    FITNESS_CERTIFICATE,
    OTHER;

    public static DocumentType parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Document type is required.");
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (DocumentType type : values()) {
            if (type.name().equals(normalized)) {
                return type;
            }
        }
        throw new IllegalArgumentException(
                "Invalid document type '" + raw.trim()
                        + "'. Allowed values: REGISTRATION, TAX_TOKEN, INSURANCE, FITNESS_CERTIFICATE, OTHER.");
    }
}
