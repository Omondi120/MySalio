# Saves an emulator screenshot to build\screens\NAME.png, optionally after tapping a point first.
#   powershell -ExecutionPolicy Bypass -File tools\shot.ps1 -Name budget -Tap 810,2280
# Order: -Back, -Tap x,y, -Start (open the app), -Type text (digits only), -Then x,y, then the screenshot.
param([string]$Name = 'screen', [string]$Tap, [string]$Then, [string]$Type, [switch]$Back, [switch]$Start, [int]$Wait = 10)
# -File passes "320,1327" as one string, so points are given as "x,y" text and split here
$tapXY = if ($Tap) { $Tap -split '[, ]+' } else { $null }
$thenXY = if ($Then) { $Then -split '[, ]+' } else { $null }
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
$shots = Join-Path (Split-Path -Parent $PSScriptRoot) 'build\screens'
New-Item -ItemType Directory -Force $shots | Out-Null
if ($Back) { & $adb shell input keyevent 4; Start-Sleep 2 }
if ($tapXY) { & $adb shell input tap $tapXY[0] $tapXY[1]; Start-Sleep $Wait }
if ($Start) { & $adb shell am start -n 'app.mysalio.debug/app.mysalio.android.MainActivity'; Start-Sleep 8 }
if ($Type) { & $adb shell input text $Type; Start-Sleep $Wait }
if ($thenXY) { & $adb shell input tap $thenXY[0] $thenXY[1]; Start-Sleep $Wait }
& $adb shell screencap -p /data/local/tmp/shot.png
& $adb pull /data/local/tmp/shot.png (Join-Path $shots "$Name.png")
& $adb shell wm size
Write-Host "DONE: $Name"
