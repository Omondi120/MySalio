# Builds the Android app and runs its unit tests, using Android Studio's Java. Usage (from the android folder):
#   powershell -ExecutionPolicy Bypass -File tools\build.ps1            # tests + debug APK
#   powershell -ExecutionPolicy Bypass -File tools\build.ps1 installDebug
# Output is also saved to build\last-build.log.
param([string[]]$Tasks = @(':app:testDebugUnitTest', ':app:assembleDebug'))
$ErrorActionPreference = 'Continue'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
New-Item -ItemType Directory -Force build | Out-Null
$log = Join-Path $root 'build\last-build.log'

if (-not (Test-Path gradlew.bat)) {
    # First run: make the Gradle wrapper from the downloaded Gradle 9.6.0
    & "$env:USERPROFILE\.gradle\manual\gradle-9.6.0\bin\gradle.bat" wrapper --gradle-version 9.6.0 *>&1 | Tee-Object -FilePath $log
}
& .\gradlew.bat @Tasks --console=plain *>&1 | Tee-Object -FilePath $log -Append
$code = $LASTEXITCODE
"EXIT CODE: $code" | Tee-Object -FilePath $log -Append
exit $code
