# Starts the whole ClinicAI app: database (Docker), backend and frontend.
# Usage: double-click start.cmd, or run .\start.ps1 from PowerShell.
# Secrets (JWT_SECRET, AI_API_KEY) are read from your environment variables, never from this file.

$root = $PSScriptRoot

Write-Host "1/3 Pornesc baza de date..." -ForegroundColor Cyan
docker info *> $null
if ($LASTEXITCODE -ne 0) {
    Write-Host "Docker nu ruleaza. Deschide Docker Desktop si incearca din nou." -ForegroundColor Red
    Read-Host "Apasa Enter pentru a inchide"
    exit 1
}
docker compose -f "$root\docker-compose.yml" up -d
if ($LASTEXITCODE -ne 0) {
    Write-Host "Baza de date nu a pornit." -ForegroundColor Red
    Read-Host "Apasa Enter pentru a inchide"
    exit 1
}

if (-not $env:AI_API_KEY) {
    Write-Host "AI_API_KEY nu este setat: chat-ul AI nu va functiona (restul site-ului da)." -ForegroundColor Yellow
}

Write-Host "2/3 Pornesc backend-ul intr-o fereastra noua (http://localhost:8080)..." -ForegroundColor Cyan
Start-Process powershell -WorkingDirectory "$root\backend" -ArgumentList @(
    "-NoExit", "-Command", "`$host.UI.RawUI.WindowTitle = 'ClinicAI backend'; .\mvnw.cmd spring-boot:run"
)

Write-Host "3/3 Pornesc frontend-ul intr-o fereastra noua (http://localhost:5173)..." -ForegroundColor Cyan
$frontendCmd = "`$host.UI.RawUI.WindowTitle = 'ClinicAI frontend'; "
if (-not (Test-Path "$root\frontend\node_modules")) { $frontendCmd += "npm install; " }
$frontendCmd += "npm run dev"
Start-Process powershell -WorkingDirectory "$root\frontend" -ArgumentList @("-NoExit", "-Command", $frontendCmd)

Write-Host "Astept sa porneasca backend-ul (poate dura un minut)..." -ForegroundColor Cyan
$ready = $false
for ($i = 0; $i -lt 90; $i++) {
    try {
        Invoke-WebRequest "http://localhost:8080/api/specialties" -UseBasicParsing -TimeoutSec 2 *> $null
        $ready = $true
        break
    } catch {
        Start-Sleep -Seconds 2
    }
}

if ($ready) {
    Write-Host "Gata! Deschid http://localhost:5173" -ForegroundColor Green
} else {
    Write-Host "Backend-ul inca nu raspunde; verifica fereastra 'ClinicAI backend'." -ForegroundColor Yellow
}
Start-Process "http://localhost:5173"
Write-Host "Pentru oprire: inchide cele doua ferestre si ruleaza 'docker compose down'."
