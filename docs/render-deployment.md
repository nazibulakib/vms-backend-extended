# Render Deployment Guide (New Render Account)

This guide explains how to deploy `vms-backend-extended` to a new Render account using Docker and Render PostgreSQL, and how to connect the deployed Flutter Web frontend (`vms-frontend-extended`).

> [!IMPORTANT]
> Never commit real database URLs, passwords, or `.env` files to Git. Set all sensitive values only in the Render and Netlify dashboards.

---

## Architecture & Runtime Behavior on Render

- **Port & Network Interface**: Render dynamically assigns `PORT` at runtime. `application.yml` configures `server.address: 0.0.0.0` and `server.port: ${PORT:${SERVER_PORT:8080}}`, with context path `/api/v1`.
- **Docker Build & Heap Sizing**: `Dockerfile` runs `mvn --batch-mode --no-transfer-progress verify` during build and launches the JAR with `-XX:MaxRAMPercentage=75.0` so Java 17 fits within Render Free's 512 MB container memory limit.
- **Health Check**: `GET /api/v1/health/database` is public and executes `SELECT 1`, returning `200 OK` when PostgreSQL is reachable or `503 Service Unavailable` otherwise.
- **Schema Management**: Hibernate DDL auto-generation is intentionally disabled (`ddl-auto: none`). You must apply [`schema-postgresql.sql`](schema-postgresql.sql) once to your Render PostgreSQL database.

---

## Document Persistence Across Deployments

Render **Free** Web Services use an ephemeral container filesystem and **do not support Persistent Disks**—any files written to local disk (`VMS_STORAGE_PROVIDER=local`) are lost on redeploy, restart, or spin-down.

To preserve uploaded vehicle documents behind the `DocumentStorageService` interface, choose one of these options:

| Storage Option | `VMS_STORAGE_PROVIDER` | Persistence on Render | Notes |
| --- | --- | --- | --- |
| **Database blobs (Free-tier friendly)** | `database` | Survives web service restarts & redeploys | Stores files in `stored_document_contents` inside Render PostgreSQL (`DatabaseDocumentStorageService`). Subject to Render Free Postgres 1 GB storage cap and 30-day Free DB expiry. |
| **Local / Persistent Disk (Paid Web Service)** | `local` | Survives restarts **only** when a paid Render Persistent Disk is mounted at `VMS_STORAGE_LOCAL_DIR` (e.g., `/var/data/vehicle-documents`) | Default for local development; **ephemeral on Render Free**. |
| **External Object Storage (Recommended long-term)** | Custom `DocumentStorageService` bean (e.g., S3 / Cloudflare R2 / GCS) | Durable & independent of DB/container limits | Implement `DocumentStorageService` for production scale. |

---

## Option A: Deploy via Render Blueprint (`render.yaml`)

This repository includes [`render.yaml`](../render.yaml), which provisions both the PostgreSQL database (`stark-vms-db`) and Docker Web Service (`stark-vms-backend`) in the same region, sets `VMS_STORAGE_PROVIDER=database`, and sets `healthCheckPath: /api/v1/health/database`.

### Steps you must complete in your Render Dashboard

1. **Create Blueprint**: In your new Render account, click **New + → Blueprint**, connect your Git repository, and select the branch containing `vms-backend-extended` (set Root Directory if needed so `render.yaml` is at the service root).
2. **Fill prompted secrets** (`sync: false` variables):
   - `VMS_AUTH_USERNAME`: login email (e.g., `vms.admin@starkgroup.local`)
   - `VMS_AUTH_PASSWORD`: strong password for the course account
   - `CORS_ALLOWED_ORIGIN_PATTERNS`: your deployed frontend origin (e.g., `https://your-site.netlify.app`)
3. **Apply PostgreSQL Schema (one-time)**:
   - After `stark-vms-db` finishes provisioning, open its **Connect → External Connection** (or Render psql shell) and run [`docs/schema-postgresql.sql`](schema-postgresql.sql):
     ```bash
     psql "<EXTERNAL_CONNECTION_STRING_FROM_RENDER>" -f docs/schema-postgresql.sql
     ```
   - *(If upgrading an existing Assignment 1 database, run [`docs/migration-v2-postgresql.sql`](migration-v2-postgresql.sql) instead.)*
4. **Verify Health Check**: Wait for the service deploy to go green and open `https://<your-render-service>.onrender.com/api/v1/health/database` — expect `{"database":"UP","status":"UP"}`.

---

## Option B: Manual Render Dashboard Setup (Without Blueprint)

If you create resources manually in the Render Dashboard:

### 1. Provision PostgreSQL
1. Click **New + → PostgreSQL**.
2. Choose a name (e.g., `stark-vms-db`), database `vms_db`, user `vms_app`, and select a **region** (e.g., `Singapore` or `Oregon`).
3. Choose **Free** (note: 1 GB limit, expires after 30 days) or a paid plan, then create.
4. Apply [`docs/schema-postgresql.sql`](schema-postgresql.sql) using the database's External Connection string with `psql`.
5. Copy the **Internal** host, port (`5432`), database name, username, and password (do **not** use the External host for the web service).

### 2. Create Docker Web Service
1. Click **New + → Web Service** and connect your backend repository.
2. Select the **same region** as your PostgreSQL database.
3. Configure service settings:
   - **Language / Runtime**: `Docker`
   - **Dockerfile Path**: `./Dockerfile`
   - **Docker Context**: `.`
   - **Health Check Path**: `/api/v1/health/database`
4. Add **Environment Variables**:

| Variable | Example / Placeholder Value | Required |
| --- | --- | --- |
| `DB_URL` | `jdbc:postgresql://<internal-host>:5432/<database-name>` | Yes |
| `DB_USERNAME` | `<render-postgres-username>` | Yes |
| `DB_PASSWORD` | `<render-postgres-password>` | Yes |
| `VMS_AUTH_USERNAME` | `vms.admin@starkgroup.local` | Yes |
| `VMS_AUTH_PASSWORD` | `<strong-account-password>` | Yes |
| `VMS_AUTH_TOKEN_TTL_SECONDS` | `28800` | No (default `28800`) |
| `CORS_ALLOWED_ORIGIN_PATTERNS` | `https://your-frontend.netlify.app` | Yes (for browser CORS) |
| `VMS_DOC_EXPIRING_SOON_DAYS` | `30` | No (default `30`) |
| `VMS_DOC_MAX_FILE_SIZE_BYTES` | `10485760` | No (default 10 MB) |
| `VMS_STORAGE_PROVIDER` | `database` *(or `local` with a paid Persistent Disk)* | Recommended `database` on Free |
| `VMS_STORAGE_LOCAL_DIR` | `/var/data/vehicle-documents` *(only when `local` + Persistent Disk)* | Only for `local` |

---

## Frontend Configuration (`vms-frontend-extended`)

1. In your Netlify site (or Flutter Web build pipeline), set the build environment variable:
   ```text
   API_BASE_URL=https://<your-render-service>.onrender.com/api/v1
   ```
   `scripts/netlify-build.sh` compiles `API_BASE_URL` into `EnvConfig.apiBaseUrl` (`--dart-define=API_BASE_URL=...`) and enforces an `https://.../api/v1` URL.
2. Redeploy the frontend after updating `API_BASE_URL`.
3. Ensure `CORS_ALLOWED_ORIGIN_PATTERNS` on Render exactly matches the deployed frontend origin (no trailing slash, e.g., `https://your-site.netlify.app`; comma-separate multiple origins if needed).
