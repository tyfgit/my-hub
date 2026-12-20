# Loads repo-root .env into the current process environment (values are never printed),
# then starts the backend API via Maven wrapper.
# Usage: pwsh -File infra/dev/run-api.ps1
$ErrorActionPreference = "Stop"

$root = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$envFile = Join-Path $root ".env"
if (Test-Path -LiteralPath $envFile) {
    Get-Content -LiteralPath $envFile | ForEach-Object {
        if ($_ -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=(.*)$') {
            $name = $Matches[1]
            $val = $Matches[2].Trim().Trim('"').Trim("'")
            if (-not [Environment]::GetEnvironmentVariable($name, 'Process')) {
                [Environment]::SetEnvironmentVariable($name, $val, 'Process')
            }
        }
    }
} else {
    Write-Error "Missing .env at repo root. Copy .env.example and fill values first."
}

Push-Location (Join-Path $root "services\api")
try {
    & .\mvnw.cmd -q -B spring-boot:run
} finally {
    Pop-Location
}