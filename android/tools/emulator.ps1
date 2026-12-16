# Starts the Android emulator (if none is running), installs the debug app, optionally loads test data, opens the app
# and saves a screenshot. Usage (from the android folder):
#   powershell -ExecutionPolicy Bypass -File tools\emulator.ps1 [-TestData] [-Shot name]
param([switch]$TestData, [string]$Shot = 'home')
$ErrorActionPreference = 'Continue'
$sdk = "$env:LOCALAPPDATA\Android\Sdk"
$adb = "$sdk\platform-tools\adb.exe"
$root = Split-Path -Parent $PSScriptRoot
$apk = "$env:USERPROFILE\.mysalio-build\android\app\outputs\apk\debug\app-debug.apk"
$pkg = 'app.mysalio.debug'
$shots = Join-Path $root 'build\screens'
New-Item -ItemType Directory -Force $shots | Out-Null

if (-not ((& $adb devices) -match 'emulator-\d+\s+device')) {
    $avd = (& "$sdk\emulator\emulator.exe" -list-avds | Select-Object -First 1)
    Write-Host "Starting emulator $avd ..."
    Start-Process "$sdk\emulator\emulator.exe" -ArgumentList '-avd', $avd, '-no-snapshot-save', '-no-boot-anim'
    & $adb wait-for-device
    do { Start-Sleep 3 } until ((& $adb shell getprop sys.boot_completed) -match '1')
    Write-Host 'Emulator booted.'
}
# On a slow PC the system services come up well after "boot completed": wait for the package manager,
# then give the rest of the system a moment to settle
do { Start-Sleep 5 } until ((& $adb shell pm path android 2>$null) -match 'package:')
& $adb shell settings put global hide_error_dialogs 1
Start-Sleep 30
Write-Host 'Emulator ready.'

& $adb install -r $apk
if ($TestData) {
    $today = (& $adb shell date +%F).Trim()
    $tmp = Join-Path $shots 'test-data.json'
    & "$env:LOCALAPPDATA\Programs\Python\Python313\python.exe" -I (Join-Path $PSScriptRoot 'make_test_data.py') $tmp $today
    & $adb shell am force-stop $pkg
    & $adb push $tmp /data/local/tmp/mysalio.json
    & $adb shell run-as $pkg mkdir -p files
    & $adb shell run-as $pkg cp /data/local/tmp/mysalio.json files/mysalio.json
    & $adb shell rm /data/local/tmp/mysalio.json
}
& $adb shell am start -n "$pkg/app.mysalio.android.MainActivity"
Start-Sleep 6
& $adb shell screencap -p /data/local/tmp/mysalio.png
& $adb pull /data/local/tmp/mysalio.png (Join-Path $shots "$Shot.png")
Write-Host "DONE: $shots\$Shot.png"
