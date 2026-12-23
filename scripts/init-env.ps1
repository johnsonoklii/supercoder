$ErrorActionPreference = 'Stop'
$taskRoot = Split-Path -Parent $PSScriptRoot
$taskEnvPath = Join-Path $taskRoot 'infra/.env'
if (Test-Path -LiteralPath $taskEnvPath) {
    $taskExisting = [System.IO.File]::ReadAllText($taskEnvPath)
    if ($taskExisting -notmatch '(?m)^GIT_CREDENTIAL_KEY=') {
        $taskGitKey = [byte[]]::new(32)
        [System.Security.Cryptography.RandomNumberGenerator]::Fill($taskGitKey)
        [System.IO.File]::AppendAllText($taskEnvPath, "`nGIT_CREDENTIAL_KEY=$([Convert]::ToBase64String($taskGitKey))`n", [System.Text.UTF8Encoding]::new($false))
        Write-Output 'Added a Git credential encryption key; keeping existing database credentials.'
    } else {
        Write-Output 'infra/.env already exists; keeping existing credentials.'
    }
    exit 0
}
$taskRandom = [byte[]]::new(32)
[System.Security.Cryptography.RandomNumberGenerator]::Fill($taskRandom)
$taskPassword = [Convert]::ToHexString($taskRandom).ToLowerInvariant()
$taskGitKey = [byte[]]::new(32)
[System.Security.Cryptography.RandomNumberGenerator]::Fill($taskGitKey)
$taskContents = "POSTGRES_DB=supercoder`nPOSTGRES_USER=supercoder`nPOSTGRES_PASSWORD=$taskPassword`nPOSTGRES_PORT=15432`nGIT_CREDENTIAL_KEY=$([Convert]::ToBase64String($taskGitKey))`n"
[System.IO.File]::WriteAllText($taskEnvPath, $taskContents, [System.Text.UTF8Encoding]::new($false))
Write-Output 'Created infra/.env with a generated database password and Git credential encryption key.'
