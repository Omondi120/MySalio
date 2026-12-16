# Saves an emulator screenshot to build\screens\NAME.png, optionally after tapping a point first.
#   powershell -ExecutionPolicy Bypass -File tools\shot.ps1 -Name budget -Tap 810,2280
param([string]$Name = 'screen', [string]$Tap, [string]$Then, [switch]$Back, [switch]$Start, [int]$Wait = 3)
# -File passes "320,1327" as one string, so points are given as "x,y" text and split here
if ($Tap) { $Tap = $Tap -split '[, ]+' }
if ($Then) { $Then = $Then -split '[, ]+' }
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
$shots = Join-Path (Split-Path -Parent $PSScriptRoot) 'build\screens'
New-Item -ItemType Directory -Force $shots | Out-Null
if ($Back) { & $adb shell input keyevent 4; Start-Sleep 2 }
if ($Tap) { & $adb shell input tap $Tap[0] $Tap[1]; Start-Sleep $Wait }
if ($Start) { & $adb shell am start -n 'app.mysalio.debug/app.mysalio.android.MainActivity'; Start-Sleep 8 }
if ($Then) { & $adb shell input tap $Then[0] $Then[1]; Start-Sleep $Wait }
& $adb shell screencap -p /data/local/tmp/shot.png
& $adb pull /data/local/tmp/shot.png (Join-Path $shots "$Name.png")
& $adb shell wm size
Write-Host "DONE: $Name"
