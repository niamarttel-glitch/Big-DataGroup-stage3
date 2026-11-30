# Coordinación con Hazelcast

Hazelcast corre dentro de cada worker (no hay servidor aparte). Es un componente **compartido por los dos diseños**
(A: copias locales del índice, B: índice distribuido); debe declararse así en el informe.

## Variables de entorno
| Variable | Significado | Por defecto |
|---|---|---|
| `HZ_ENABLED` | `false` arranca el worker sin clúster | `true` |
| `HZ_DISCOVERY` | `tcp` o `multicast` | `tcp` |
| `HZ_MEMBERS` | (tcp) IPs de los nodos separadas por comas | vacío |
| `HZ_PORT` | puerto local | `5701` |
| `HZ_INTERFACE` | interfaz a usar, admite comodines (`100.*.*.*` para Tailscale) | todas |
| `HZ_PUBLIC_ADDRESS` | dirección que se anuncia a los demás | automática |
| `HZ_BACKUP_COUNT` | copias de cada partición (1 = tolera perder 1 nodo) | `1` |
| `HZ_CLUSTER_NAME` | nombre del clúster | `search-engine` |
| `TASK_LEASE_MS` | tiempo que un worker "posee" una tarea sin renovar | `30000` |
| `TASK_MAX_ATTEMPTS` | intentos antes de marcar la tarea como FAILED | `3` |

## Qué garantiza el tablero de tareas
- `POST /internal/tasks/{ingest|index}/{id}` es idempotente: la misma tarea se guarda una sola vez (sin descargas duplicadas).
- `POST /internal/claims/{type}` reclama una tarea de forma atómica y da un *lease*.
- Si el worker cae, el lease caduca y otro worker la reclama (el contador `attempts` sube).
- Solo el dueño actual puede completar o renovar: un worker que perdió el lease recibe 409 y no pisa el resultado.
- El reloj usado es el del clúster, no el de cada PC.

## Documentos compartidos
`PUT /internal/documents/{id}` guarda un texto con su SHA-256; `GET /internal/documents/{id}` lo lee desde **cualquier** worker.

## Límites a declarar
- Con `HZ_BACKUP_COUNT=1` se tolera perder 1 nodo; perder 2 a la vez puede perder particiones (test de límite).
- Los datos viven en memoria: si cae todo el clúster se pierden (persistencia en disco pendiente).
- Las rutas `/internal/*` no deben exponerse por el gateway público.

## Probar con dos máquinas (Tailscale)
Máquina A (IP 100.64.0.1) y B (100.64.0.2), en ambas:
```
$env:HZ_MEMBERS="100.64.0.1,100.64.0.2"; $env:HZ_INTERFACE="100.*.*.*"
```
Comprobar puertos antes de arrancar: `Test-NetConnection <ip> -Port 5701`.
Resultado esperado: `GET /internal/cluster/members` en cualquiera muestra `size: 2`.
