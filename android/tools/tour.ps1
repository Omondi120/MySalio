# Screenshots every tab of the running debug app into build\screens (emulator only).
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
$shots = Join-Path (Split-Path -Parent $PSScriptRoot) 'build\screens'
New-Item -ItemType Directory -Force $shots | Out-Null
function Save-Shot([string]$name) {
    & $adb shell screencap -p /data/local/tmp/shot.png
    & $adb pull /data/local/tmp/shot.png (Join-Path $shots "$name.png") | Out-Null
    Write-Host "saved $name"
}
function Send-Tap([int]$x, [int]$y, [int]$wait = 12) { & $adb shell input tap $x $y; Start-Sleep $wait }   # slow PC: give each tap time

# A slow emulator keeps showing "isn't responding" dialogs for its own launcher/System UI; hide them (emulator only)
& $adb shell settings put global hide_error_dialogs 1
& $adb shell settings put global anr_show_background 0
& $adb shell input keyevent 4; Start-Sleep 2   # closes a dialog already on screen
& $adb shell am start -S -n 'app.mysalio.debug/app.mysalio.android.MainActivity' | Out-Null   # -S: fresh start on Home
Start-Sleep 20
Save-Shot 'home'
& $adb shell input swipe 540 1800 540 600 400; Start-Sleep 10; Save-Shot 'home2'
Send-Tap 402 2210; Save-Shot 'records'
Send-Tap 677 2210; Save-Shot 'budget'
& $adb shell input swipe 540 1800 540 600 400; Start-Sleep 10; Save-Shot 'budget2'
Send-Tap 952 2210; Save-Shot 'account'
Send-Tap 127 2210
Send-Tap 964 2010 15; Save-Shot 'add'
& $adb shell input keyevent 4
Write-Host 'DONE: tour'
