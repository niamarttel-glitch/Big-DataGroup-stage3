# Worker (roles intercambiables)

Un mismo jar puede ser ingestor, indexador, buscador (y opcionalmente `control`).
El rol se decide al arrancar con variables de entorno, sin recompilar.

| Variable | Significado | Por defecto |
|---|---|---|
| `WORKER_ROLES` | `ingest`, `index`, `search`, `control` separados por comas | `ingest,index,search` |
| `WORKER_PORT` | puerto HTTP | `7010` |
| `WORKER_ID` | identidad del worker | `{hostname}-{puerto}` |
| `NODE_HOSTNAME` | fuerza el hostname mostrado | el del equipo |

Un rol no activado no tiene rutas (responde 404). Otras variables de los servicios
(`INGESTION_DATALAKE_PATH`, `INDEXING_SERVICE_URL`...) siguen funcionando igual que en el Stage 2.
Si un worker tiene `index` y `search` a la vez, pon `INDEXING_SERVICE_URL=http://localhost:<WORKER_PORT>`
(el valor por defecto apunta al puerto 7002).

## Compilar y arrancar
```
mvn clean package
# Linux
WORKER_ROLES=ingest,index,search WORKER_PORT=7010 ./scripts/start-worker.sh
# Windows PowerShell
$env:WORKER_ROLES="ingest,index,search"; $env:WORKER_PORT="7010"; .\scripts\start-worker.ps1
```

## Evidencia nodo-por-tarea
- Cada respuesta HTTP lleva `X-Request-Id`, `X-Worker-Id` y `X-Node-Host`.
- Cada petición (salvo `/health`) escribe una línea JSON con `host`, `worker_id`, `pid`, `request_id`, `role`, `status`.
- `GET /worker/info` muestra host, pid, roles, CPUs y hilos de la JVM.
- Matriz: `python scripts/node_task_matrix.py logs/*.log`
