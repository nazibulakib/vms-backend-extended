-- Incremental migration from Assignment 1 schema for MySQL 8+.
-- Run once on an existing vms_db that already has the Assignment 1 vehicles table.

CREATE TABLE IF NOT EXISTS drivers (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(120) NOT NULL,
    phone VARCHAR(32) NOT NULL,
    license_number VARCHAR(64) NOT NULL UNIQUE,
    license_expiry_date DATE NULL,
    status VARCHAR(32) NOT NULL,
    notes VARCHAR(500) NULL,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL
);

ALTER TABLE vehicles ADD COLUMN driver_id BIGINT NULL UNIQUE;
ALTER TABLE vehicles ADD CONSTRAINT fk_vehicles_driver FOREIGN KEY (driver_id) REFERENCES drivers (id);

UPDATE vehicles
SET status = CASE
    WHEN UPPER(TRIM(status)) = 'ACTIVE' THEN 'ACTIVE'
    WHEN UPPER(TRIM(status)) = 'INACTIVE' THEN 'INACTIVE'
    WHEN UPPER(TRIM(status)) IN ('MAINTENANCE', 'IN MAINTENANCE') THEN 'MAINTENANCE'
    ELSE 'ACTIVE'
END;

CREATE TABLE IF NOT EXISTS vehicle_documents (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    vehicle_id BIGINT NOT NULL,
    document_type VARCHAR(64) NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    content_type VARCHAR(120) NOT NULL,
    file_size BIGINT NOT NULL,
    storage_key VARCHAR(500) NOT NULL UNIQUE,
    expiry_date DATE NULL,
    notes VARCHAR(500) NULL,
    uploaded_at DATETIME(6) NOT NULL,
    INDEX idx_vehicle_documents_vehicle_id (vehicle_id),
    INDEX idx_vehicle_documents_expiry_date (expiry_date),
    CONSTRAINT fk_vehicle_documents_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS maintenance_records (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    vehicle_id BIGINT NOT NULL,
    service_date DATE NOT NULL,
    maintenance_type VARCHAR(100) NOT NULL,
    cost DECIMAL(12, 2) NOT NULL,
    vendor VARCHAR(150) NOT NULL,
    notes VARCHAR(1000) NULL,
    created_at DATETIME(6) NOT NULL,
    INDEX idx_maintenance_records_vehicle_date (vehicle_id, service_date DESC),
    CONSTRAINT fk_maintenance_records_vehicle FOREIGN KEY (vehicle_id) REFERENCES vehicles (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS stored_document_contents (
    storage_key VARCHAR(500) PRIMARY KEY,
    content LONGBLOB NOT NULL,
    created_at DATETIME(6) NOT NULL
);
