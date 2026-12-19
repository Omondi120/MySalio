# Compiles the core and its tests with the Kotlin compiler bundled in Android Studio and runs them with JUnit 4.
# No Gradle or downloads needed. Usage (from the core folder):  powershell -ExecutionPolicy Bypass -File tools\test-jvm.ps1
$ErrorActionPreference = 'Stop'
$studio = 'C:\Program Files\Android\Android Studio'
$env:JAVA_HOME = "$studio\jbr"
$kotlinc = "$studio\plugins\Kotlin\kotlinc"
$lib = "$kotlinc\lib"
$root = Split-Path -Parent $PSScriptRoot
$out = Join-Path $root 'build\jvm-test'
if (Test-Path $out) { Remove-Item -Recurse -Force $out }
New-Item -ItemType Directory -Force $out | Out-Null

$cp = @("$lib\kotlin-test.jar", "$lib\kotlin-test-junit.jar", "$studio\lib\junit4.jar") -join ';'
$sources = @(Get-ChildItem -Recurse -Filter *.kt (Join-Path $root 'src\commonMain'), (Join-Path $root 'src\commonTest') | ForEach-Object { $_.FullName }) + (Join-Path $PSScriptRoot 'JvmTestRunner.kt')

Write-Host "Compiling $($sources.Count) files..."
& "$kotlinc\bin\kotlinc-jvm.bat" -nowarn -classpath $cp -d $out @sources
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed' }

Write-Host 'Running tests...'
& "$env:JAVA_HOME\bin\java.exe" -cp "$out;$cp;$lib\kotlin-stdlib.jar" JvmTestRunnerKt app.mysalio.core.GoldenTest app.mysalio.core.SpokenTest
exit $LASTEXITCODE
