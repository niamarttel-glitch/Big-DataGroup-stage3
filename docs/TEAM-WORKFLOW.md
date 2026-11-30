# Team workflow (Stage 3)

## Branches
- `main`: always builds (`mvn clean test`). Only changed through Pull Requests.
- One branch per person and topic: `p1/worker-roles`, `p2/design-b-hazelcast`, `p3/benchmarks`.
- Rebase on `main` before opening a PR: `git fetch origin && git rebase origin/main`.

## Ownership (to avoid conflicts)
| Area | Owner | Notes |
|---|---|---|
| `common/` (node context, logging) | Person 1 | Others only consume it |
| Worker roles, work claiming, Design A | Person 1 | `ingestion-service`, `control-module`, publication code |
| Design B, discovery/routing configs | Person 2 | `deploy/design-b/`, `deploy/consul-nginx/` |
| Benchmarks, chaos scripts, report | Person 3 | `scripts/`, `results/` |
| `pom.xml` root, `README.md`, `docs/` | Shared | Small commits, PR with 1 review |

Rule: do not edit files owned by someone else without telling them; if needed, ask for a change in their PR.

## Conventions
- Every service reads configuration only from environment variables (documented in README).
- Run IDs: `<design>-<scenario>-<yyyymmdd>-<nn>`, e.g. `A-nodeloss1-20261205-01`.
- Raw results go in `results/<run_id>/`; generated runtime data (`data/`) is never committed.
