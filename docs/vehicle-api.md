# Vehicle, Document, and Maintenance API

The API is served under `/api/v1`. All endpoints require `Authorization: Bearer <accessToken>` returned by `POST /auth/login`. See [auth-api.md](auth-api.md).

## Vehicle Status & Expiry Enums

- **Vehicle Status (`status`)**: `ACTIVE`, `INACTIVE`, `MAINTENANCE` (validated strictly on backend).
- **Document Type (`documentType`)**: `REGISTRATION`, `TAX_TOKEN`, `INSURANCE`, `FITNESS_CERTIFICATE`, `OTHER`.
- **Document Expiry Status (`expiryStatus`)**: `EXPIRED`, `EXPIRING_SOON`, `VALID`, `NO_EXPIRY`.
  - Documents with `expiryDate == null` always evaluate to `NO_EXPIRY` and are never treated as expired.
  - The expiring-soon window is configured once via `app.documents.expiring-soon-days` (`VMS_DOC_EXPIRING_SOON_DAYS`, default `30`).
- **Vehicle Expiry Aggregate (`expiryStatus`)**: `EXPIRED`, `EXPIRING_SOON`, `VALID`, `NONE`.

## Vehicle Endpoints

| Method | Path | Description | Success |
| --- | --- | --- | --- |
| `POST` | `/vehicles` | Create a vehicle | `201 Created` + `Location` |
| `GET` | `/vehicles` | Server-side search, filter, sort, and paginate vehicles | `200 OK` (`PagedResponse<VehicleResponse>`) |
| `GET` | `/vehicles/{id}` | Read one vehicle with driver, expiry, and maintenance summary | `200 OK` |
| `PUT` | `/vehicles/{id}` | Replace vehicle fields (preserves driver, docs, maintenance) | `200 OK` |
| `PATCH` | `/vehicles/{id}/status` | Update vehicle status (`{ "status": "MAINTENANCE" }`) | `200 OK` |
| `PUT` | `/vehicles/{id}/driver` | Assign or change driver (`{ "driverId": 5 }`) | `200 OK` |
| `DELETE` | `/vehicles/{id}/driver` | Unassign current driver | `200 OK` |
| `DELETE` | `/vehicles/{id}` | Delete vehicle, documents, stored files, and maintenance | `204 No Content` |

### `GET /vehicles` Query Parameters

- `search`: optional substring search across `vehicleNumber`, `brand`, `model`, `company`, `type`, `driver.fullName`, `driver.licenseNumber`.
- `status`: optional (`ACTIVE`, `INACTIVE`, `MAINTENANCE`).
- `expiryStatus`: optional (`EXPIRED`, `EXPIRING_SOON`, `VALID`, `NONE`).
- `driverId`: optional `Long`.
- `assigned`: optional `boolean` (`true` or `false`).
- `page`: `0`-based page index (default `0`).
- `size`: page size `1..100` (default `10`).
- `sortBy`: allowlisted sort field (`vehicleNumber`, `company`, `type`, `brand`, `model`, `status`, `id`; default `vehicleNumber`).
- `sortDir`: `asc` or `desc` (default `asc`).

## Vehicle Document Endpoints

| Method | Path | Description | Success |
| --- | --- | --- | --- |
| `GET` | `/vehicles/{vehicleId}/documents` | List documents and expiry counts | `200 OK` |
| `POST` | `/vehicles/{vehicleId}/documents` | Upload `multipart/form-data` (`file`, `documentType`, optional `expiryDate`, optional `notes`) | `201 Created` |
| `GET` | `/vehicles/{vehicleId}/documents/{documentId}/file` | Authenticated file download/view (`?download=true` for attachment) | `200 OK` binary stream |
| `DELETE` | `/vehicles/{vehicleId}/documents/{documentId}` | Delete document metadata and stored file | `204 No Content` |

Allowed upload extensions: `.pdf`, `.png`, `.jpg`, `.jpeg`, `.webp`. Maximum file size defaults to 10 MB (`VMS_DOC_MAX_FILE_SIZE_BYTES`).

## Maintenance Endpoints

| Method | Path | Description | Success |
| --- | --- | --- | --- |
| `GET` | `/vehicles/{vehicleId}/maintenance` | List maintenance records newest first (`serviceDate DESC, id DESC`) with `totalRecords`, `totalCost`, `latestServiceDate` | `200 OK` |
| `POST` | `/vehicles/{vehicleId}/maintenance` | Create maintenance record (`serviceDate`, `maintenanceType`, `cost`, `vendor`, optional `notes`) | `201 Created` |
| `DELETE` | `/vehicles/{vehicleId}/maintenance/{recordId}` | Delete maintenance record | `204 No Content` |
