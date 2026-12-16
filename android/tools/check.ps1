# Build + unit tests; if they pass, install on the emulator and screenshot every tab (emulator only).
#   powershell -ExecutionPolicy Bypass -File tools\check.ps1 [-TestData]
param([switch]$TestData)
& powershell -NoProfile -ExecutionPolicy Bypass -File "$PSScriptRoot\build.ps1"
if ($LASTEXITCODE -ne 0) { Write-Host 'BUILD FAILED: not installing'; exit 1 }
if ($TestData) { & powershell -NoProfile -ExecutionPolicy Bypass -File "$PSScriptRoot\emulator.ps1" -TestData -Shot start }
else { & powershell -NoProfile -ExecutionPolicy Bypass -File "$PSScriptRoot\emulator.ps1" -Shot start }
& powershell -NoProfile -ExecutionPolicy Bypass -File "$PSScriptRoot\tour.ps1"
