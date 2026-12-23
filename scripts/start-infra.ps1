$ErrorActionPreference = 'Stop'
$taskRoot = Split-Path -Parent $PSScriptRoot
& (Join-Path $PSScriptRoot 'init-env.ps1')
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
$taskLinuxRoot = '/mnt/' + $taskRoot.Substring(0, 1).ToLowerInvariant() + $taskRoot.Substring(2).Replace('\', '/')
& wsl.exe --exec docker compose --project-directory "$taskLinuxRoot/infra" up -d --wait
if ($LASTEXITCODE -ne 0) { throw 'WSL Docker middleware startup failed.' }
