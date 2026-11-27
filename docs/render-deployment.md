# Render Deployment Guide (TiDB Cloud MySQL)

This guide deploys `vms-backend-extended` to Render and connects it to the TiDB Cloud Starter MySQL-compatible cluster. The Flutter Web application remains in `vms-frontend-extended`.

> [!IMPORTANT]
> Never commit database URLs, database passwords, application passwords, or `.env` files. Set secrets only in the Render dashboard.

## Runtime and health checks

- Render assigns `PORT`; the service listens on `0.0.0.0` with context path `/api/v1`.
- The Docker image builds the Spring Boot service for Java 17 and sizes the JVM heap for Render Free's memory limit.
- `GET /api/v1/health/database` runs `SELECT 1` and returns `200` when the database is reachable.
- Hibernate schema generation is disabled. Create `vms_db` in TiDB Cloud and apply [`schema-mysql.sql`](schema-mysql.sql) before the first deployment.
- TiDB Cloud Starter requires TLS. The Render profile uses MySQL Connector/J with `sslMode=VERIFY_IDENTITY`; the Java runtime trusts the TiDB Cloud certificate chain.

## 1. Prepare TiDB Cloud

1. Create or open the TiDB Cloud Starter cluster in Singapore.
2. In SQL Editor, run `CREATE DATABASE IF NOT EXISTS vms_db;`, select `vms_db`, then run the contents of [`schema-mysql.sql`](schema-mysql.sql). If upgrading an existing Assignment 1 MySQL database, apply [`migration-v2-mysql.sql`](migration-v2-mysql.sql) instead.
3. In the cluster's Connect dialog, generate and save the database password in a password manager. Do not put it in Git or chat.
4. In TiDB's IP Access List, allow the outbound CIDR ranges shown on the Render web service's **Connect → Outbound** tab. Render can use any address in those published ranges, so allowlisting only one observed address may fail after a restart. Keep the list limited to Render's published ranges.

## 2. Configure the Render web service

The repository's Blueprint defines the Render web service and TiDB JDBC URL. It does not provision PostgreSQL. For an existing Render service, open **Environment** and set:

| Variable | Value |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `render` |
| `DB_URL` | `jdbc:mysql://gateway01.ap-southeast-1.prod.aws.tidbcloud.com:4000/vms_db?sslMode=VERIFY_IDENTITY` |
| `DB_USERNAME` | TiDB Connect dialog username (for this cluster, the username shown there) |
| `DB_PASSWORD` | The generated TiDB password |
| `VMS_AUTH_USERNAME` | Login email for the VMS account |
| `VMS_AUTH_PASSWORD` | A strong VMS account password |
| `CORS_ALLOWED_ORIGIN_PATTERNS` | Exact deployed frontend origin, such as `https://your-site.netlify.app` |
| `VMS_STORAGE_PROVIDER` | `database` |

Keep `VMS_AUTH_TOKEN_TTL_SECONDS=28800`, `VMS_DOC_EXPIRING_SOON_DAYS=30`, and `VMS_DOC_MAX_FILE_SIZE_BYTES=10485760` unless you need different values. Set the service health check path to `/api/v1/health/database`, then save the variables and deploy.

## 3. Preserve uploaded documents

Render Free web services have ephemeral filesystems. With `VMS_STORAGE_PROVIDER=database`, document bytes are stored in `stored_document_contents` in TiDB, so uploaded documents survive service restarts and redeploys. TiDB Starter has free usage limits; monitor storage and request-unit usage in the TiDB console.

## 4. Connect the frontend

Set the frontend build variable `API_BASE_URL` to `https://<your-render-service>.onrender.com/api/v1`, redeploy the frontend, and make sure the Render `CORS_ALLOWED_ORIGIN_PATTERNS` exactly matches its deployed origin (no trailing slash).

## Troubleshooting

- **Connection refused / timeout:** confirm the TiDB cluster is active and Render's outbound ranges are in TiDB's IP Access List.
- **TLS or certificate error:** keep `sslMode=VERIFY_IDENTITY` in `DB_URL`; do not disable certificate verification.
- **Access denied:** confirm the username and generated password from the TiDB Connect dialog.
- **Table does not exist:** confirm `vms_db` is selected and `schema-mysql.sql` was applied successfully.
- **Health check is 503:** inspect Render runtime logs for the database error before changing the health check.
