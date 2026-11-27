-- Full schema for local MySQL 8+.
-- Keep this schema aligned with JPA entities; Hibernate DDL is disabled.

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

CREATE TABLE IF NOT EXISTS vehicles (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    vehicle_number VARCHAR(64) NOT NULL UNIQUE,
    company VARCHAR(120) NOT NULL,
    vehicle_type VARCHAR(64) NOT NULL,
    brand VARCHAR(100) NOT NULL,
    model VARCHAR(100) NOT NULL,
    status VARCHAR(64) NOT NULL,
    driver_id BIGINT NULL UNIQUE,
    CONSTRAINT fk_vehicles_driver FOREIGN KEY (driver_id) REFERENCES drivers (id)
);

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

-- Optional durable binary storage table when VMS_STORAGE_PROVIDER=database.
CREATE TABLE IF NOT EXISTS stored_document_contents (
    storage_key VARCHAR(500) PRIMARY KEY,
    content LONGBLOB NOT NULL,
    created_at DATETIME(6) NOT NULL
);
