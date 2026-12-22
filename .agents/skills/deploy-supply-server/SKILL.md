---
name: deploy-supply-server
description: >-
  Build supply-wasm artifacts locally on Windows and deploy prebuilt server,
  Wasm web client, and Flyway migrations to the LAN server (192.168.1.200)
  over SSH/Docker. Use when the user asks to deploy, update, ship, or roll out
  changes to 192.168.1.200, rebuild and upload artifacts, run migrations, or
  reset the server database.
---

# Deploy `supply-wasm` (Local Build → Prebuilt Upload)

All compilation and Wasm optimization happen **locally** on Windows. The server (`root@192.168.1.200`, Debian 9 kernel `4.9`, tight RAM without swap) only receives prebuilt archives and runs lightweight Docker containers — never run Gradle on the server.

## Server Layout

- Releases: `/opt/supply-human/releases/<YYYYMMDD-HHMM>/{server,web,migrations}`
- Secrets (never print): `/opt/supply-human/.env` (`ERP_DB_PASSWORD`)
- Network: `supply-human-net` (`172.22.0.0/16`, gateway `172.22.0.1`, bridge `br-76fd75a8477b`)
- Containers:
  - `supply-human-postgres` (`postgres:16-bookworm`, volume `supply-human-pgdata`)
  - `supply-human-api` (`eclipse-temurin:21-jre`, port `8080`, volume `supply-human-storage:/var/lib/erp/storage`)
  - `supply-human-web` (`nginx:alpine`, port `8081:80`)
- Host proxy (for ChatGPT OAuth / OpenAI API): `xray.service` on `127.0.0.1:10808` (SOCKS5), `127.0.0.1:10809` (HTTP), and `172.22.0.1:10809` (Docker bridge HTTP, allowed via `ufw` on `br-76fd75a8477b`).

## Standard Deploy Workflow

Use [scripts/deploy.ps1](./scripts/deploy.ps1) from the repository root:

```powershell
# Full build + deploy (preserves live DB, users, sessions, storage, proxy, AI settings)
.\.agents\skills\deploy-supply-server\scripts\deploy.ps1

# Frontend only (zero API downtime, zero dropped WebSocket sessions)
.\.agents\skills\deploy-supply-server\scripts\deploy.ps1 -WebOnly

# Backend only
.\.agents\skills\deploy-supply-server\scripts\deploy.ps1 -ServerOnly

# Upload already-built artifacts without running Gradle again
.\.agents\skills\deploy-supply-server\scripts\deploy.ps1 -SkipBuild

# Apply newly added Flyway migrations without wiping data
.\.agents\skills\deploy-supply-server\scripts\deploy.ps1 -RunMigrations
```

### Clean DB Reset (ONLY when explicitly requested)

Wiping the database destroys all data and uploads. Confirm with the user first, then pass both flags:

```powershell
.\.agents\skills\deploy-supply-server\scripts\deploy.ps1 -ResetDb -ConfirmResetDb
```

This drops/recreates `erp`, wipes `supply-human-storage`, applies all Flyway migrations (`flyway/flyway:10` with `--security-opt seccomp=unconfined`), applies [scripts/seed_roles.sql](./scripts/seed_roles.sql), and starts `supply-human-api` with `ERP_SEED_EMPLOYEES=true`.

## Critical Gotchas (Learned on Production)

1. **Always use `tar -czf`, never PowerShell `Compress-Archive`** — `Compress-Archive` writes backslash path separators (`\`), which break Linux `unzip`.
2. **Always strip `\r` (CRLF) before piping bash scripts via SSH** (`$script -replace "\`r", ""`). Trailing `\r` breaks `curl` URLs, `ls` paths, and `grep` patterns.
3. **Pass `--security-opt seccomp=unconfined` to `flyway/flyway:10` and `supply-human-api`** — Debian 9's older seccomp blocks `pthread_create` (`EPERM`) in modern Java/glibc images.
4. **Never run `EmployeeSeedService` on an empty `roles` table** — Flyway migrations do not insert rows into `roles`. Always apply [scripts/seed_roles.sql](./scripts/seed_roles.sql) after migrations and before starting the API with `ERP_SEED_EMPLOYEES=true`.
5. **Preserve `supply-human-api` runtime env on recreate**:
   - `ERP_ASSISTANT_ENABLED=true`
   - `ERP_SEED_EMPLOYEES=true` (idempotent; remove before setting `ERP_PRODUCTION=true`)
   - `JAVA_OPTS` pointing HTTP/HTTPS proxy to `172.22.0.1:10809` with `nonProxyHosts` excluding `localhost|127.0.0.1|supply-human-postgres|192.168.*|10.*|172.*`
6. **Tell users to refresh (`F5` / `Ctrl+Shift+R`)** after a frontend deploy so open browser tabs load the new hashed `.wasm` bundle and drop stale WebSocket clients.

## Manual Verification Checklist

After running `deploy.ps1`:

1. Confirm `http://192.168.1.200:8080/api/health` returns `200` with `"status":"UP","database":"UP"` and `Access-Control-Allow-Origin: http://192.168.1.200:8081`.
2. Confirm `http://192.168.1.200:8081/` returns `200` and the new `*.wasm` asset returns `200` with `Content-Type: application/wasm`.
3. When UI changes were deployed, open `http://192.168.1.200:8081/` in a browser and check console errors, network `4xx/5xx`, and the changed screens.
4. Remind about **rollback**: previous releases remain under `/opt/supply-human/releases/<old-tag>/`; to roll back, recreate `supply-human-api` and/or `supply-human-web` pointing the bind mount back to the previous tag.
