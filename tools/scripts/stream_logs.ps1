# Real-time Stream Logging for Lava Game Turbo Ultra
param(
    [string]$DeviceId = "SPLUKI25IB005618"
)

$AdbPath = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
if (-not (Test-Path $AdbPath)) {
    $AdbPath = "adb"
}

Write-Host "==================================================" -ForegroundColor Cyan
Write-Host "  LAVA GAME TURBO ULTRA - LIVE TELEMETRY LOGS     " -ForegroundColor Yellow
Write-Host "  Filtering tags: [LavaTurbo], Governor, SurfaceFlinger" -ForegroundColor Gray
Write-Host "==================================================" -ForegroundColor Cyan

& $AdbPath -s $DeviceId logcat -c
& $AdbPath -s $DeviceId logcat -v time -s "LavaTurbo:V" "PerformanceGovernor:D" "SurfaceFlingerFps:D" "ThermalNode:D" "EsportsAudioEngine:D" "GamingDpi:D"
