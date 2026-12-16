# Runs the Laravel backend on this PC for the emulator (which reaches it at http://10.0.2.2:8000).
#   powershell -ExecutionPolicy Bypass -File tools\backend.ps1        # this PC and the emulator only
#   powershell -ExecutionPolicy Bypass -File tools\backend.ps1 -Lan   # also phones on the same Wi-Fi (tools\build-phone.ps1)
# -Lan needs Windows Firewall to allow TCP 8000 from the local network (see android\README.md).
# Sign-in codes are written to backend\storage\logs\laravel.log while SMS_DRIVER=log; tools\last-code.ps1 shows the latest.
param([switch]$Lan)
$php = "$env:LOCALAPPDATA\envkit\services\php\8.4.28\php.exe"
Set-Location (Join-Path (Split-Path -Parent (Split-Path -Parent $PSScriptRoot)) 'backend')
& $php artisan migrate --force
$listen = if ($Lan) { '0.0.0.0' } else { '127.0.0.1' }
& $php artisan serve --host=$listen --port=8000
