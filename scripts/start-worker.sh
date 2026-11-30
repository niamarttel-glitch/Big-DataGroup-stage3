#!/usr/bin/env bash
# Usage: WORKER_ROLES=ingest,index,search WORKER_PORT=7010 ./scripts/start-worker.sh
# Logs: stdout (JSON lines) -> logs/<worker_id>.log ; Javalin/slf4j output -> stderr.
set -euo pipefail
cd "$(dirname "$0")/.."
JAR=$(ls worker/target/worker-*-shaded.jar | head -n 1)
mkdir -p logs
WORKER_ID="${WORKER_ID:-$(hostname)-${WORKER_PORT:-7010}}"
export WORKER_ID
exec java -jar "$JAR" >> "logs/${WORKER_ID}.log"
