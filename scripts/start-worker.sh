#!/usr/bin/env bash
# Usage: WORKER_ROLES=ingest,index,search WORKER_PORT=7010 ./scripts/start-worker.sh
# Logs: stdout (JSON lines) -> logs/<worker_id>.log ; Javalin/Hazelcast output -> stderr.
set -euo pipefail
cd "$(dirname "$0")/.."
JAR=$(ls worker/target/worker-*-shaded.jar | head -n 1)
mkdir -p logs
WORKER_ID="${WORKER_ID:-$(hostname)-${WORKER_PORT:-7010}}"
export WORKER_ID
# Flags recommended by Hazelcast for Java 17
HZ_JVM="--add-modules java.se --add-exports java.base/jdk.internal.ref=ALL-UNNAMED \
--add-opens java.base/java.lang=ALL-UNNAMED --add-opens java.base/sun.nio.ch=ALL-UNNAMED \
--add-opens java.management/sun.management=ALL-UNNAMED \
--add-opens jdk.management/com.sun.management.internal=ALL-UNNAMED"
# shellcheck disable=SC2086
exec java $HZ_JVM -jar "$JAR" >> "logs/${WORKER_ID}.log"
