# Builds the shared Kotlin core for the browser and copies it into web\src\core (committed, so the web app
# builds without Java). Run after changing anything in ..\core. Uses the Android project's Gradle wrapper.
$web = Split-Path -Parent $PSScriptRoot
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
& (Join-Path $web '..\android\gradlew.bat') -p (Join-Path $web '..\core') exportWeb --console=plain
"EXIT CODE: $LASTEXITCODE"
exit $LASTEXITCODE
