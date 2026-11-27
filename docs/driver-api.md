# Driver and Dashboard API

All endpoints under `/api/v1` require `Authorization: Bearer <accessToken>`.

## Driver Endpoints

| Method | Path | Description | Success |
| --- | --- | --- | --- |
| `GET` | `/drivers` | Server-side search, filter, sort, and paginate drivers | `200 OK` (`PagedResponse<DriverResponse>`) |
| `POST` | `/drivers` | Register a new driver | `201 Created` + `Location` |
| `GET` | `/drivers/{id}` | Read driver details including `assignedVehicle` | `200 OK` |
| `PUT` | `/drivers/{id}` | Update driver details | `200 OK` |
| `DELETE` | `/drivers/{id}` | Delete an unassigned driver | `204 No Content` |

### Driver Fields & Validation

- `fullName` (required, max 120)
- `phone` (required, 6–32 chars matching `[0-9+()\\-\\s]+`)
- `licenseNumber` (required, max 64, normalized uppercase, **unique**)
- `licenseExpiryDate` (optional `YYYY-MM-DD`)
- `status` (`ACTIVE` or `INACTIVE`)
- `notes` (optional, max 500)

### Driver–Vehicle Assignment Rules

1. **1-to-1 Active Assignment**: Each vehicle can have at most one driver (`vehicles.driver_id` unique FK), and each driver can be assigned to at most one vehicle at a time. Assigning an already-assigned driver to another vehicle returns `409 Conflict`.
2. **Active Drivers Only**: Only `ACTIVE` drivers can be assigned to a vehicle (`409 Conflict` for `INACTIVE` drivers).
3. **Protected Assigned Drivers**: Setting an assigned driver to `INACTIVE` or deleting an assigned driver is blocked with `409 Conflict` until the driver is unassigned from their vehicle.

### `GET /drivers` Query Parameters

- `search`: searches `fullName`, `licenseNumber`, `phone`.
- `status`: `ACTIVE` or `INACTIVE`.
- `assigned`: `true` or `false`.
- `page` (default `0`), `size` (`1..100`, default `10`).
- `sortBy`: allowlisted (`fullName`, `licenseNumber`, `status`, `licenseExpiryDate`, `id`; default `fullName`).
- `sortDir`: `asc` or `desc` (default `asc`).

## Dashboard Endpoint

- `GET /dashboard/summary`: Computes and returns aggregate fleet, driver, document-expiry, and maintenance statistics (`totalVehicles`, `activeVehicles`, `maintenanceVehicles`, `inactiveVehicles`, `assignedVehicles`, `totalDrivers`, `activeDrivers`, `expiringSoonDays`, `expiredDocumentsCount`, `expiringSoonDocumentsCount`, `vehiclesWithExpiredDocsCount`, `vehiclesWithExpiringSoonDocsCount`, `totalMaintenanceRecords`, `totalMaintenanceCost`, `maintenanceCountLast30Days`, `maintenanceCostLast30Days`, `vehiclesByType`, `vehiclesByCompany`, `attentionDocuments`, `recentMaintenance`).
