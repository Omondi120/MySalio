# Runs the Laravel backend on this PC for the emulator (which reaches it at http://10.0.2.2:8000).
# Sign-in codes are written to backend\storage\logs\laravel.log while SMS_DRIVER=log.
$php = "$env:LOCALAPPDATA\envkit\services\php\8.4.28\php.exe"
Set-Location (Join-Path (Split-Path -Parent (Split-Path -Parent $PSScriptRoot)) 'backend')
& $php artisan migrate --force
& $php artisan serve --host=127.0.0.1 --port=8000
