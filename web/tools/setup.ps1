# Installs the web packages OUTSIDE OneDrive, so OneDrive doesn't upload thousands of package files:
# npm runs in %USERPROFILE%\.mysalio-build\web-deps (a copy of package.json), and web\node_modules is a folder link
# to the node_modules it makes there. Run again after changing package.json. Uses EnvKit's Node.js.
$web = Split-Path -Parent $PSScriptRoot
$deps = Join-Path $env:USERPROFILE '.mysalio-build\web-deps'
$nm = Join-Path $web 'node_modules'
$node = Join-Path $env:LOCALAPPDATA 'envkit\services\nodejs\26.4.0'
$env:Path = "$node;$env:Path"

New-Item -ItemType Directory -Force $deps | Out-Null
Copy-Item (Join-Path $web 'package.json') $deps -Force
if (Test-Path (Join-Path $web 'package-lock.json')) { Copy-Item (Join-Path $web 'package-lock.json') $deps -Force }
Push-Location $deps
& "$node\npm.cmd" install --no-audit --no-fund
$code = $LASTEXITCODE
Pop-Location
if ($code -ne 0) { exit $code }
Copy-Item (Join-Path $deps 'package-lock.json') $web -Force   # the lock file is committed

# Replace a real node_modules folder (from running npm in web\ directly) with the link
$item = Get-Item $nm -Force -ErrorAction SilentlyContinue
if ($item -and -not ($item.Attributes -band [IO.FileAttributes]::ReparsePoint)) { Remove-Item $nm -Recurse -Force }
if (-not (Test-Path $nm)) { New-Item -ItemType Junction -Path $nm -Target (Join-Path $deps 'node_modules') | Out-Null }
Write-Host "Packages installed; web\node_modules links to $deps\node_modules"
