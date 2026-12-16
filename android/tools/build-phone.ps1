# Builds the debug app for a real phone on the same Wi-Fi as this PC, so it can sign in and sync with the backend
# here (run tools\backend.ps1 -Lan). The phone build talks to this PC's Wi-Fi address instead of the emulator's 10.0.2.2.
#   powershell -ExecutionPolicy Bypass -File tools\build-phone.ps1
# The APK is copied to Downloads\MySalio-phone.apk. If this PC's Wi-Fi address changes, build again.
param([string]$Address)
if (-not $Address) {
    $Address = (Get-NetIPAddress -AddressFamily IPv4 -InterfaceAlias 'Wi-Fi' -ErrorAction SilentlyContinue |
        Where-Object { $_.IPAddress -notlike '169.254*' } | Select-Object -First 1).IPAddress
}
if (-not $Address) { throw 'No Wi-Fi address found. Connect to Wi-Fi, or pass -Address <this PC''s address>.' }
$api = "http://${Address}:8000/api/"
"Phone build will sync with $api"

& (Join-Path $PSScriptRoot 'build.ps1') -Tasks ':app:assembleDebug', "-Papi=$api"
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

$apk = Join-Path $env:USERPROFILE '.mysalio-build\android\app\outputs\apk\debug\app-debug.apk'
$out = Join-Path $env:USERPROFILE 'Downloads\MySalio-phone.apk'
Copy-Item $apk $out -Force
"Phone APK: $out"
