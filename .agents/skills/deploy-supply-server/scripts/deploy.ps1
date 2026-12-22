[CmdletBinding()]
param(
    [string]$HostAddr = "192.168.1.200",
    [string]$User = "root",
    [string]$Tag = (Get-Date -Format "yyyyMMdd-HHmm"),
    [switch]$ServerOnly,
    [switch]$WebOnly,
    [switch]$SkipBuild,
    [switch]$RunMigrations,
    [switch]$ResetDb,
    [switch]$ConfirmResetDb
)

$ErrorActionPreference = "Stop"

if ($ServerOnly -and $WebOnly) {
    throw "Cannot specify both -ServerOnly and -WebOnly."
}
if ($ResetDb -and -not $ConfirmResetDb) {
    throw "Refusing to wipe database without -ConfirmResetDb."
}

$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..\..\..\..")).Path
$DeployDir = Join-Path $RepoRoot ".local\deploy\$Tag"
$ServerDist = Join-Path $RepoRoot "server\build\install\server"
$WebDist = Join-Path $RepoRoot "app\webApp\build\dist\wasmJs\productionExecutable"
$MigrationsDir = Join-Path $RepoRoot "server\src\main\resources\db\migration"
$SeedRolesSql = Join-Path $PSScriptRoot "seed_roles.sql"

$DeployServer = -not $WebOnly
$DeployWeb = -not $ServerOnly
$NeedMigrations = $RunMigrations -or $ResetDb

$SshTarget = "$User@$HostAddr"
$RemoteBase = "/opt/supply-human/releases/$Tag"

function Invoke-RemoteBash {
    param([string]$Script)
    $normalized = ($Script -replace "`r`n", "`n") -replace "`r", ""
    $normalized | ssh -o BatchMode=yes $SshTarget "bash -s"
    if ($LASTEXITCODE -ne 0) {
        throw "Remote command failed with exit code $LASTEXITCODE"
    }
}

Push-Location $RepoRoot
try {
    # 1. Local Gradle build
    if (-not $SkipBuild) {
        $tasks = @()
        if ($DeployServer) { $tasks += ":server:installDist" }
        if ($DeployWeb) { $tasks += ":app:webApp:wasmJsBrowserDistribution" }
        Write-Host "==> Building locally: $($tasks -join ' ')" -ForegroundColor Cyan
        & (Join-Path $RepoRoot "gradlew.bat") @tasks
        if ($LASTEXITCODE -ne 0) {
            throw "Gradle build failed with exit code $LASTEXITCODE"
        }
    }

    # Verify required local artifacts exist
    if ($DeployServer -and -not (Test-Path (Join-Path $ServerDist "bin\server"))) {
        throw "Server dist not found at $ServerDist"
    }
    if ($DeployWeb -and -not (Test-Path (Join-Path $WebDist "index.html"))) {
        throw "Web dist not found at $WebDist"
    }

    # 2. Package with tar (never Compress-Archive on Windows -> Linux)
    New-Item -ItemType Directory -Force -Path $DeployDir | Out-Null
    $uploads = @()

    if ($DeployServer) {
        $serverTar = Join-Path $DeployDir "server.tar.gz"
        Remove-Item $serverTar -ErrorAction SilentlyContinue
        Write-Host "==> Packing server.tar.gz" -ForegroundColor Cyan
        tar -czf $serverTar -C $ServerDist .
        if ($LASTEXITCODE -ne 0) { throw "tar server failed" }
        $uploads += $serverTar
    }

    if ($DeployWeb) {
        $webTar = Join-Path $DeployDir "web.tar.gz"
        Remove-Item $webTar -ErrorAction SilentlyContinue
        Write-Host "==> Packing web.tar.gz" -ForegroundColor Cyan
        tar -czf $webTar -C $WebDist .
        if ($LASTEXITCODE -ne 0) { throw "tar web failed" }
        $uploads += $webTar
    }

    if ($NeedMigrations) {
        $migTar = Join-Path $DeployDir "migrations.tar.gz"
        Remove-Item $migTar -ErrorAction SilentlyContinue
        Write-Host "==> Packing migrations.tar.gz" -ForegroundColor Cyan
        tar -czf $migTar -C $MigrationsDir .
        if ($LASTEXITCODE -ne 0) { throw "tar migrations failed" }
        $uploads += $migTar
        if ($ResetDb) {
            $uploads += $SeedRolesSql
        }
    }

    # 3. Create remote release dirs and upload
    Write-Host "==> Uploading artifacts to ${SshTarget}:$RemoteBase" -ForegroundColor Cyan
    Invoke-RemoteBash "mkdir -p '$RemoteBase/server' '$RemoteBase/web' '$RemoteBase/migrations'"
    scp -o BatchMode=yes @uploads "${SshTarget}:$RemoteBase/"
    if ($LASTEXITCODE -ne 0) { throw "scp upload failed" }

    # 4. Unpack and deploy
    $deployServerFlag = if ($DeployServer) { "1" } else { "0" }
    $deployWebFlag = if ($DeployWeb) { "1" } else { "0" }
    $runMigFlag = if ($NeedMigrations) { "1" } else { "0" }
    $resetDbFlag = if ($ResetDb) { "1" } else { "0" }

    $remoteScript = @'
set -euo pipefail
BASE="__BASE__"
DEPLOY_SERVER="__DEPLOY_SERVER__"
DEPLOY_WEB="__DEPLOY_WEB__"
RUN_MIG="__RUN_MIG__"
RESET_DB="__RESET_DB__"
HOST_ADDR="__HOST_ADDR__"

set -a
source /opt/supply-human/.env
set +a

if [ "$DEPLOY_SERVER" = "1" ]; then
  echo "=== Unpacking server ==="
  tar -xzf "$BASE/server.tar.gz" -C "$BASE/server"
  rm -f "$BASE/server.tar.gz"
  sed -i 's/\r$//' "$BASE/server/bin/server"
  chmod +x "$BASE/server/bin/server"
fi

if [ "$DEPLOY_WEB" = "1" ]; then
  echo "=== Unpacking web ==="
  tar -xzf "$BASE/web.tar.gz" -C "$BASE/web"
  rm -f "$BASE/web.tar.gz"
fi

if [ "$RUN_MIG" = "1" ]; then
  echo "=== Unpacking migrations ==="
  tar -xzf "$BASE/migrations.tar.gz" -C "$BASE/migrations"
  rm -f "$BASE/migrations.tar.gz"
fi

if [ "$RESET_DB" = "1" ]; then
  echo "=== Stopping API & wiping database + storage ==="
  docker stop supply-human-api || true
  docker rm supply-human-api || true
  rm -rf /var/lib/docker/volumes/supply-human-storage/_data/*
  docker exec supply-human-postgres psql -U erp -d postgres -v ON_ERROR_STOP=1 -c "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname = 'erp' AND pid <> pg_backend_pid();"
  docker exec supply-human-postgres psql -U erp -d postgres -v ON_ERROR_STOP=1 -c "DROP DATABASE IF EXISTS erp;"
  docker exec supply-human-postgres psql -U erp -d postgres -v ON_ERROR_STOP=1 -c "CREATE DATABASE erp OWNER erp;"
fi

if [ "$RUN_MIG" = "1" ]; then
  echo "=== Running Flyway migrations ==="
  docker run --rm --security-opt seccomp=unconfined --network supply-human-net \
    -v "$BASE/migrations:/flyway/sql:ro" \
    flyway/flyway:10 \
    -url="jdbc:postgresql://supply-human-postgres:5432/erp" \
    -user="erp" \
    -password="$ERP_DB_PASSWORD" \
    -connectRetries=10 \
    migrate
fi

if [ "$RESET_DB" = "1" ]; then
  echo "=== Seeding standard roles ==="
  docker exec -i supply-human-postgres psql -U erp -d erp -v ON_ERROR_STOP=1 < "$BASE/seed_roles.sql"
fi

if [ "$DEPLOY_SERVER" = "1" ] || [ "$RESET_DB" = "1" ]; then
  SERVER_MOUNT="$BASE/server"
  if [ "$DEPLOY_SERVER" != "1" ]; then
    SERVER_MOUNT="$(docker inspect supply-human-api --format '{{range .Mounts}}{{if eq .Destination "/app"}}{{.Source}}{{end}}{{end}}' 2>/dev/null || echo "$BASE/server")"
  fi
  echo "=== Starting supply-human-api from $SERVER_MOUNT ==="
  docker stop supply-human-api || true
  docker rm supply-human-api || true
  docker run -d --name supply-human-api \
    --restart unless-stopped \
    --security-opt seccomp=unconfined \
    --network supply-human-net \
    -p 8080:8080 \
    -w /app \
    -v "$SERVER_MOUNT:/app:ro" \
    -v supply-human-storage:/var/lib/erp/storage \
    -e PORT=8080 \
    -e ERP_DB_URL=jdbc:postgresql://supply-human-postgres:5432/erp \
    -e ERP_DB_USER=erp \
    -e "ERP_DB_PASSWORD=$ERP_DB_PASSWORD" \
    -e "ERP_ALLOWED_ORIGINS=http://$HOST_ADDR:8081" \
    -e ERP_STORAGE_PATH=/var/lib/erp/storage \
    -e ERP_ASSISTANT_ENABLED=true \
    -e ERP_SEED_EMPLOYEES=true \
    -e "JAVA_OPTS=-Dhttp.proxyHost=172.22.0.1 -Dhttp.proxyPort=10809 -Dhttps.proxyHost=172.22.0.1 -Dhttps.proxyPort=10809 -Dhttp.nonProxyHosts=localhost|127.0.0.1|supply-human-postgres|192.168.*|10.*|172.*" \
    eclipse-temurin:21-jre bash ./bin/server
fi

if [ "$DEPLOY_WEB" = "1" ]; then
  echo "=== Starting supply-human-web from $BASE/web ==="
  docker stop supply-human-web || true
  docker rm supply-human-web || true
  docker run -d --name supply-human-web \
    --restart unless-stopped \
    -p 8081:80 \
    -v "$BASE/web:/usr/share/nginx/html:ro" \
    nginx:alpine nginx -g 'daemon off;'
fi

if [ "$DEPLOY_SERVER" = "1" ] || [ "$RESET_DB" = "1" ]; then
  echo "=== Waiting for API health ==="
  for i in $(seq 1 40); do
    if curl -fsS -m 2 http://127.0.0.1:8080/api/health >/dev/null 2>&1; then
      echo "API ready after ${i}s"
      break
    fi
    sleep 1
  done
fi

docker ps --filter name=supply-human --format '{{.Names}} | {{.Status}} | {{.Ports}}'
'@
    $remoteScript = $remoteScript.
        Replace("__BASE__", $RemoteBase).
        Replace("__DEPLOY_SERVER__", $deployServerFlag).
        Replace("__DEPLOY_WEB__", $deployWebFlag).
        Replace("__RUN_MIG__", $runMigFlag).
        Replace("__RESET_DB__", $resetDbFlag).
        Replace("__HOST_ADDR__", $HostAddr)

    Write-Host "==> Deploying on $HostAddr (release $Tag)" -ForegroundColor Cyan
    Invoke-RemoteBash $remoteScript

    # 5. External verification from workstation
    Write-Host "==> Verifying endpoints from workstation" -ForegroundColor Cyan
    $health = Invoke-WebRequest -Uri "http://${HostAddr}:8080/api/health" -Headers @{ Origin = "http://${HostAddr}:8081" } -TimeoutSec 10 -UseBasicParsing
    Write-Host "API health: $($health.StatusCode) | ACAO=$($health.Headers['Access-Control-Allow-Origin']) | $($health.Content)" -ForegroundColor Green

    $web = Invoke-WebRequest -Uri "http://${HostAddr}:8081/" -Method Head -TimeoutSec 10 -UseBasicParsing
    Write-Host "Web root:   $($web.StatusCode) | $($web.Headers['Content-Type'])" -ForegroundColor Green

    if ($DeployWeb) {
        $wasmFile = Get-ChildItem $WebDist -Filter "*.wasm" | Sort-Object Length -Descending | Select-Object -First 1
        if ($wasmFile) {
            $wasmResp = Invoke-WebRequest -Uri "http://${HostAddr}:8081/$($wasmFile.Name)" -Method Head -TimeoutSec 10 -UseBasicParsing
            Write-Host "Wasm asset: $($wasmFile.Name) -> $($wasmResp.StatusCode) | $($wasmResp.Headers['Content-Type'])" -ForegroundColor Green
        }
    }

    Write-Host "==> Deploy $Tag completed successfully." -ForegroundColor Green
}
finally {
    Pop-Location
}
