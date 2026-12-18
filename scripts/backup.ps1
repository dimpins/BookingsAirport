$ErrorActionPreference = 'Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)
$directory = New-Item -ItemType Directory -Force -Path backups
$file = 'booking-' + (Get-Date -Format 'yyyyMMdd-HHmmss-fff') + '.dump'
$path = Join-Path $directory.FullName $file

docker compose exec -T postgres sh -ec 'pg_dump -U $POSTGRES_USER -d $POSTGRES_DB -Fc -f /tmp/booking-latest.dump && pg_restore --list /tmp/booking-latest.dump >/dev/null'
if ($LASTEXITCODE -ne 0) { throw 'pg_dump / pg_restore' }
docker compose cp "postgres:/tmp/booking-latest.dump" $path
if ($LASTEXITCODE -ne 0) { throw 'docker compose cp' }
Write-Output $path
