# Runs SyncE2ETest: two simulated phones syncing through the backend on this PC (start tools\backend.ps1 first).
Set-Location (Split-Path -Parent $PSScriptRoot)
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
& .\gradlew.bat :app:testDebugUnitTest --tests app.mysalio.android.SyncE2ETest '-Pe2e=http://127.0.0.1:8000/api/' --rerun --console=plain
"EXIT CODE: $LASTEXITCODE"
