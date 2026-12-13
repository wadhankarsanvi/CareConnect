param(
    [int]$Port = 0
)

# JDK 21
$jdk = Get-ChildItem "C:\Program Files\Eclipse Adoptium" -Directory -Filter "jdk-21*" | Sort-Object Name -Descending | Select-Object -First 1
if (-not $jdk) { Write-Host "JDK 21 not found"; exit 1 }
$env:JAVA_HOME = $jdk.FullName
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
$env:JAVA_TOOL_OPTIONS = "-Duser.timezone=UTC"

# Database (Docker, port 5433)
docker compose -f "$PSScriptRoot\..\docker-compose.yml" up -d
Start-Sleep -Seconds 8

# Load .env, then fill in database defaults if .env doesn't have them
Get-Content "$PSScriptRoot\.env" | ForEach-Object {
  if ($_ -match '^\s*([^#=\s][^=]*)=(.*)$') { [Environment]::SetEnvironmentVariable($matches[1].Trim(), $matches[2].Trim(), 'Process') }
}
if (-not $env:DATABASE_URL)      { $env:DATABASE_URL = "jdbc:postgresql://localhost:5433/careconnect" }
if (-not $env:DATABASE_USERNAME) { $env:DATABASE_USERNAME = "careconnect" }
if (-not $env:DATABASE_PASSWORD) { $env:DATABASE_PASSWORD = "careconnect" }
if ($Port -gt 0) {
    $env:PORT = "$Port"
} elseif (-not $env:PORT) {
    $env:PORT = "8080"
}

Write-Host "DB: $env:DATABASE_URL | API: http://localhost:$env:PORT"
mvn -f "$PSScriptRoot\pom.xml" spring-boot:run "-Dspring-boot.run.arguments=--server.port=$env:PORT"