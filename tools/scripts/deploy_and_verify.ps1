# Lava Game Turbo Ultra - 1-Click Fast Deploy & Verification Script
param(
    [string]$DeviceId = "SPLUKI25IB005618"
)

$ErrorActionPreference = "Stop"
$AdbPath = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
if (-not (Test-Path $AdbPath)) {
    $AdbPath = "adb"
}

Write-Host "==================================================" -ForegroundColor Cyan
Write-Host "  LAVA GAME TURBO ULTRA - BUILD & DEPLOY ENGINE   " -ForegroundColor Yellow
Write-Host "==================================================" -ForegroundColor Cyan

# 1. Check Device Connection
Write-Host "[1/5] Checking connection to target device: $DeviceId..." -ForegroundColor Gray
$devices = & $AdbPath devices
if ($devices -notmatch $DeviceId) {
    Write-Warning "Target device $DeviceId not found in adb devices! Available devices:"
    & $AdbPath devices
    exit 1
}
Write-Host "Device detected and online." -ForegroundColor Green

# 2. Build Debug APK
Write-Host "[2/5] Compiling assembleDebug with Gradle Cache..." -ForegroundColor Gray
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$buildStartTime = Get-Date
& .\gradlew.bat assembleDebug --parallel
if ($LASTEXITCODE -ne 0) {
    Write-Error "Gradle build failed!"
    exit $LASTEXITCODE
}
$buildDuration = (Get-Date) - $buildStartTime
Write-Host "Build finished successfully in $($buildDuration.TotalSeconds.ToString('F1')) seconds." -ForegroundColor Green

# 3. Stream Install APK
Write-Host "[3/5] Installing APK via ADB Stream..." -ForegroundColor Gray
$apkPath = "app\build\outputs\apk\debug\app-debug.apk"
& $AdbPath -s $DeviceId install -r $apkPath
if ($LASTEXITCODE -ne 0) {
    Write-Error "ADB install failed!"
    exit $LASTEXITCODE
}
Write-Host "APK installed successfully." -ForegroundColor Green

# 4. Wake Screen and Launch App
Write-Host "[4/5] Waking screen and launching MainActivity..." -ForegroundColor Gray
& $AdbPath -s $DeviceId shell svc power stayon true
& $AdbPath -s $DeviceId shell input keyevent KEYCODE_WAKEUP
& $AdbPath -s $DeviceId shell am start -n com.rk.lavadashboard/.MainActivity
Start-Sleep -Milliseconds 1200

# 5. Capture Verification Screenshot
Write-Host "[5/5] Capturing verification screenshot..." -ForegroundColor Gray
$captureTime = (Get-Date).ToString("yyyyMMdd_HHmmss")
$targetPng = "tools\captures\verify_$captureTime.png"
& $AdbPath -s $DeviceId shell screencap -p /sdcard/verify.png
& $AdbPath -s $DeviceId pull /sdcard/verify.png $targetPng
Write-Host "Verification screenshot saved to: $targetPng" -ForegroundColor Cyan
Write-Host "==================================================" -ForegroundColor Cyan
Write-Host "DEPLOYMENT & ON-DEVICE VERIFICATION COMPLETE!" -ForegroundColor Green
Write-Host "==================================================" -ForegroundColor Cyan
