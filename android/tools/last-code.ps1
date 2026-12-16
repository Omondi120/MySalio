# Shows the latest sign-in code the local backend "sent". With SMS_DRIVER=log no SMS goes out: the code is written to
# backend\storage\logs\laravel.log instead. Codes expire after 10 minutes.
#   powershell -ExecutionPolicy Bypass -File tools\last-code.ps1
$log = Join-Path (Split-Path -Parent (Split-Path -Parent $PSScriptRoot)) 'backend\storage\logs\laravel.log'
$hit = if (Test-Path $log) { Select-String -Path $log -Pattern 'SMS to (\S+): Your MySalio code is (\d{6})' | Select-Object -Last 1 }
if (-not $hit) { 'No sign-in code yet. Tap "Send code" in the app first.'; exit 1 }
$when = $hit.Line.Substring(1, 19)
$phone = $hit.Matches[0].Groups[1].Value
"Code for ...$($phone.Substring($phone.Length - 3)) (sent $when): $($hit.Matches[0].Groups[2].Value)"
