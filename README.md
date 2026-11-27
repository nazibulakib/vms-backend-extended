# VMS Backend

Standalone Java Spring Boot service for the Stark Group Vehicle Management System. The Flutter Web application remains in the separate `vms-frontend-extended` repository; it is not included in this Maven build.

## Current scope

The backend includes Spring MVC, Spring Security, Spring Data JPA, Bean Validation, MySQL-compatible development and TiDB Cloud deployment, JSON authentication, server-side pagination/sorting/filtering, private document upload/download behind `DocumentStorageService`, configurable document expiry tracking, maintenance history, driver management with 1-to-1 assignment rules, and server-side dashboard aggregates.

## Authentication

`POST /api/v1/auth/login` accepts an email and password and returns an 8-hour opaque Bearer token. All vehicle, document, maintenance, driver, and dashboard endpoints—including document file downloads—require `Authorization: Bearer <accessToken>`. Read the [authentication contract](docs/auth-api.md).

## API documentation

- [Authentication API](docs/auth-api.md)
- [Vehicle, Document & Maintenance API](docs/vehicle-api.md)
- [Driver & Dashboard API](docs/driver-api.md)

## Database schema and migrations

Hibernate schema generation remains disabled (`ddl-auto: none`).

- **Fresh PostgreSQL setup**: apply [`docs/schema-postgresql.sql`](docs/schema-postgresql.sql).
- **Fresh MySQL/TiDB setup**: create `vms_db`, then apply [`docs/schema-mysql.sql`](docs/schema-mysql.sql).
- **Upgrading an existing Assignment 1 database**: apply [`docs/migration-v2-postgresql.sql`](docs/migration-v2-postgresql.sql) or [`docs/migration-v2-mysql.sql`](docs/migration-v2-mysql.sql).

## Configuration & Document Storage

Copy `.env.example` to `.env` for local development (never commit `.env` or `storage/`).

| Variable | Default | Purpose |
| --- | --- | --- |
| `DB_URL` | `jdbc:mysql://127.0.0.1:3306/vms_db` | JDBC URL (MySQL-compatible or PostgreSQL) |
| `DB_USERNAME` / `DB_PASSWORD` | `vms_app` / empty | Database credentials |
| `VMS_AUTH_USERNAME` / `VMS_AUTH_PASSWORD` | required | Course login credentials |
| `VMS_DOC_EXPIRING_SOON_DAYS` | `30` | Configurable expiring-soon threshold in days |
| `VMS_DOC_MAX_FILE_SIZE_BYTES` | `10485760` | Max upload size per document (10 MB) |
| `VMS_STORAGE_PROVIDER` | `local` | Storage provider: `local` (filesystem) or `database` (DB blobs) |
| `VMS_STORAGE_LOCAL_DIR` | `./storage/vehicle-documents` | Local filesystem root when `VMS_STORAGE_PROVIDER=local` |

### Render deployment & document persistence

See the step-by-step [Render Deployment Guide](docs/render-deployment.md) and [`render.yaml`](render.yaml) Blueprint for connecting Render to TiDB Cloud, applying `docs/schema-mysql.sql`, configuring `/api/v1/health/database`, CORS, and choosing durable storage (`VMS_STORAGE_PROVIDER=database` on Render Free vs. a paid Persistent Disk with `local`, or adding an S3/R2/GCS `DocumentStorageService` implementation).

## Run and verify

```bash
mvn test
mvn spring-boot:run
curl --fail http://localhost:8080/api/v1/health/database
```
