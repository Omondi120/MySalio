# Shuts the emulator down (when it has got stuck), then starts it again, installs the app and screenshots every tab.
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
& $adb emu kill
Start-Sleep 15
& powershell -NoProfile -ExecutionPolicy Bypass -File "$PSScriptRoot\emulator.ps1" -Shot start
& powershell -NoProfile -ExecutionPolicy Bypass -File "$PSScriptRoot\tour.ps1"
