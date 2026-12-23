$ErrorActionPreference = 'Stop'
$taskRoot = Split-Path -Parent $PSScriptRoot
if (-not (Test-Path -LiteralPath (Join-Path $taskRoot 'infra/.env'))) {
    throw 'Run scripts/start-infra.ps1 first.'
}
& (Join-Path $PSScriptRoot 'init-env.ps1')
Push-Location (Join-Path $taskRoot 'apps/scplatform')
try {
    & ./mvnw.cmd spring-boot:run
    if ($LASTEXITCODE -ne 0) { throw 'Backend startup failed.' }
} finally {
    Pop-Location
}
