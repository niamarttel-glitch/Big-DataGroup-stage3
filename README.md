# Stage 3: distributed search cluster

Search engine built in Stages 1-2, now running as interchangeable workers on a
Hazelcast cluster. **Status: work in progress** (see "Current status").

## Prerequisites
- JDK 17, Maven 3.9+
- Open TCP port 5701 between the machines of the cluster (Hazelcast)
- Python 3 (only for `scripts/node_task_matrix.py`)

## Modules
| Module | Purpose |
|---|---|
| `common` | Node identity (host, worker id, pid), request ids, structured JSON logs |
| `coordination` | Hazelcast cluster config, task board with leases, shared document store |
| `worker` | One jar that can be ingestor, indexer, searcher (and control) chosen with `WORKER_ROLES` |
| `ingestion-service`, `indexing-service`, `search-service`, `control-module` | Stage 2 services, still runnable on their own |

## Build
```powershell
mvn clean test
mvn clean package
```

## Run a worker
```powershell
$env:WORKER_ROLES="ingest,index,search"; $env:WORKER_PORT="7010"
$env:HZ_MEMBERS="<ip1>,<ip2>"        # IPs of the cluster machines
.\scripts\start-worker.ps1          # Linux: ./scripts/start-worker.sh
```
Details: `worker/README.md` (roles, evidence) and `docs/COORDINATION.md`
(cluster variables, task board guarantees, limits).

## Current status
Done: interchangeable roles, per-node evidence (headers + JSON logs), Hazelcast
cluster, shared documents with SHA-256, task claiming with leases and takeover.

Pending: worker loop that executes board tasks, Design A (versioned local index
copies), Design B (distributed index), readiness-aware `/health`, discovery and
routing, reconciliation script, benchmarks, fault tests, demo video
(link: TODO).

---

# Stage 2 reference (single machine)

## Build and run

From the repository root, build all services:

```powershell
mvn clean test
mvn package -DskipTests
```

Run each shaded JAR in a separate terminal. Keep all four terminals open:

```powershell
java -jar .\ingestion-service\target\ingestion-service-1.0.0.jar
java -jar .\indexing-service\target\indexing-service-1.0.0.jar
java -jar .\search-service\target\search-service-1.0.0.jar
java -jar .\control-module\target\control-module-1.0.0.jar
```

The services use `INGESTION_SERVICE_URL`, `INDEXING_SERVICE_URL` and
`SEARCH_PORT`/`INDEXING_PORT`/`INGESTION_PORT`/`CONTROL_PORT` for deployment
configuration. Inter-service clients support configurable
`SERVICE_CONNECT_TIMEOUT_SECONDS`, `SERVICE_REQUEST_TIMEOUT_SECONDS` and
`SERVICE_MAX_ATTEMPTS` (default: 3 attempts).

## Validation and benchmarks

PowerShell may require a temporary execution-policy bypass:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File ".\scripts\api-smoke.ps1"
powershell.exe -NoProfile -ExecutionPolicy Bypass -File ".\scripts\integration-benchmark.ps1" -Concurrency "1,2,4,8" -RequestsPerClient 50
```

The smoke test checks health, combined filters, empty results, invalid
parameters, ingestion validation and workflow status. The integration
benchmark records throughput, p50/p95/p99 latency, Java CPU time delta and
Java working-set memory in `docs/stage2-results/integration-benchmark.csv` (Stage 2 reference).

The internal JMH benchmark is `IndexingBenchmark` and measures index updates
with five warmup and ten measurement iterations.

## Data and recovery

Ingestion stores `header` and `body` files below `data/datalake`; the index is
persisted in `data/indexing/index-state.json`; workflow states are persisted
in `data/control/workflow-state.json`. Writes use temporary files and atomic
replacement where supported.

The Control Module marks failures explicitly and clients retry transient
connection I/O up to `SERVICE_MAX_ATTEMPTS`. A failed book can be retried by
calling the same endpoint again; ingestion and indexing are idempotent.

## API documentation

Contracts and examples are in:

- `docs/api-contract.md`
- `docs/search-openapi.yaml`
- `ingestion-service/docs/openapi.yaml`

The architecture and Stage 3 evolution notes are in `docs/architecture.md`.
