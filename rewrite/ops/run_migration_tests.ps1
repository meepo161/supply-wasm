param(
    [switch]$ResetDb
)

$ErrorActionPreference = "Stop"

$OpsDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$RewriteRoot = Split-Path -Parent $OpsDir
$ComposeFile = Join-Path $OpsDir "docker-compose.yml"
$MigrationDir = Join-Path $RewriteRoot "server\src\main\resources\db\migration"
$TestSql = Join-Path $OpsDir "test_migrations.sql"

$Container = "supply-rewrite-postgres-test"
$PgUser = if ($env:REWRITE_PG_USER) { $env:REWRITE_PG_USER } else { "supply_test" }
$PgDb = if ($env:REWRITE_PG_DB) { $env:REWRITE_PG_DB } else { "supply_rewrite_test" }

Write-Host "==> Starting isolated PostgreSQL 16 (port 55439, db=$PgDb)..."
docker compose -f $ComposeFile up -d --wait
if ($LASTEXITCODE -ne 0) { throw "docker compose up failed" }

if ($ResetDb) {
    Write-Host "==> Resetting schemas in $PgDb..."
    docker exec -i $Container psql -U $PgUser -d $PgDb -v ON_ERROR_STOP=1 -c @"
DROP SCHEMA IF EXISTS chat CASCADE;
DROP SCHEMA IF EXISTS approval CASCADE;
DROP SCHEMA IF EXISTS production CASCADE;
DROP SCHEMA IF EXISTS dms CASCADE;
DROP SCHEMA IF EXISTS crm CASCADE;
DROP SCHEMA IF EXISTS wms CASCADE;
DROP SCHEMA IF EXISTS planning CASCADE;
DROP SCHEMA IF EXISTS catalog CASCADE;
DROP SCHEMA IF EXISTS platform CASCADE;
DROP SCHEMA IF EXISTS iam CASCADE;
"@
    if ($LASTEXITCODE -ne 0) { throw "Schema reset failed" }
}

$Migrations = Get-ChildItem -Path $MigrationDir -Filter "V*.sql" | Sort-Object {
    if ($_.Name -match '^V(\d+)__') { [int]$matches[1] } else { 999999 }
}

foreach ($m in $Migrations) {
    Write-Host "==> Applying $($m.Name)..."
    Get-Content -Raw -Encoding UTF8 $m.FullName |
        docker exec -i $Container psql -U $PgUser -d $PgDb -v ON_ERROR_STOP=1 -q
    if ($LASTEXITCODE -ne 0) { throw "Migration failed: $($m.Name)" }
}

Write-Host "==> Running synthetic migration verification suite..."
Get-Content -Raw -Encoding UTF8 $TestSql |
    docker exec -i $Container psql -U $PgUser -d $PgDb -v ON_ERROR_STOP=1
if ($LASTEXITCODE -ne 0) { throw "Migration verification suite failed" }

Write-Host "==> Done."
