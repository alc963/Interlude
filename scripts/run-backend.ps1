$envFile = Join-Path $PSScriptRoot "..\.env"
$projectDir = Join-Path $PSScriptRoot ".."

docker compose -f (Join-Path $projectDir "docker-compose.yml") up -d postgres

$env:DB_HOST = "localhost"
$env:DB_PORT = "5432"

Get-Content $envFile |
    Where-Object { $_ -match "^\s*[^#].*=" } |
    ForEach-Object {
        $name, $value = $_ -split "=", 2
        [Environment]::SetEnvironmentVariable(
            $name.Trim(),
            $value.Trim(),
            "Process"
        )
    }

$env:SERVER_PORT = "8082"
$env:SPOTIFY_REDIRECT_URI = "http://127.0.0.1:8082/auth/spotify/callback"
$env:FRONTEND_URL = "http://127.0.0.1:8081"

Push-Location (Join-Path $PSScriptRoot "..\backend")
try {
    .\mvnw.cmd spring-boot:run
}
finally {
    Pop-Location
}