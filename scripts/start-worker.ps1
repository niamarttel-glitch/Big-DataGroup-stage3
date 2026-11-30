# Usage: $env:WORKER_ROLES="ingest,index,search"; $env:WORKER_PORT="7010"; .\scripts\start-worker.ps1
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")
$jar = (Get-ChildItem "worker\target\worker-*-shaded.jar" | Select-Object -First 1).FullName
New-Item -ItemType Directory -Force logs | Out-Null
$port = if ($env:WORKER_PORT) { $env:WORKER_PORT } else { "7010" }
if (-not $env:WORKER_ID) { $env:WORKER_ID = "$env:COMPUTERNAME-$port" }
# Flags recommended by Hazelcast for Java 17
$hzJvm = @(
  "--add-modules", "java.se",
  "--add-exports", "java.base/jdk.internal.ref=ALL-UNNAMED",
  "--add-opens", "java.base/java.lang=ALL-UNNAMED",
  "--add-opens", "java.base/sun.nio.ch=ALL-UNNAMED",
  "--add-opens", "java.management/sun.management=ALL-UNNAMED",
  "--add-opens", "jdk.management/com.sun.management.internal=ALL-UNNAMED"
)
# stdout (JSON lines) goes to the log file; stderr stays in the console
& java @hzJvm -jar $jar | Tee-Object -FilePath "logs\$($env:WORKER_ID).log" -Append
