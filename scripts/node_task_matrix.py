#!/usr/bin/env python3
"""Builds the node-by-task matrix from worker logs (JSON lines on stdout).

Usage: python scripts/node_task_matrix.py worker-a.log worker-b.log ...

Only lines with "event": "request" and a 2xx/3xx status count as executed tasks.
Output: for each (host, worker_id) the number of ingest/index/search requests and
one example request_id per role, so each cell links to evidence in the logs.
"""
import json
import sys
from collections import defaultdict

ROLES = ["ingest", "index", "search"]


def detect_encoding(path):
    """Windows PowerShell may write logs as UTF-16; detect it from the BOM."""
    with open(path, "rb") as handle:
        start = handle.read(3)
    if start[:2] in (b"\xff\xfe", b"\xfe\xff"):
        return "utf-16"
    if start == b"\xef\xbb\xbf":
        return "utf-8-sig"
    return "utf-8"


def main(paths):
    counts = defaultdict(lambda: defaultdict(int))
    example = {}
    events_read = 0
    for path in paths:
        with open(path, encoding=detect_encoding(path), errors="replace") as handle:
            for line in handle:
                line = line.strip()
                if not line.startswith("{"):
                    continue
                try:
                    entry = json.loads(line)
                except json.JSONDecodeError:
                    continue
                if entry.get("event") != "request":
                    continue
                events_read += 1
                status = entry.get("status", 0)
                role = entry.get("role")
                if role not in ROLES or not (200 <= status < 400):
                    continue
                key = (entry.get("host", "?"), entry.get("worker_id", "?"))
                counts[key][role] += 1
                example.setdefault((key, role), entry.get("request_id"))

    print(f"Read {events_read} request events from {len(paths)} file(s)", file=sys.stderr)
    header = ["host", "worker_id"] + ROLES
    print(" | ".join(header))
    for key in sorted(counts):
        cells = []
        for role in ROLES:
            n = counts[key][role]
            cells.append(f"{n} (e.g. {example[(key, role)]})" if n else "0")
        print(" | ".join([key[0], key[1]] + cells))
    missing = [(k, r) for k in counts for r in ROLES if counts[k][r] == 0]
    if missing:
        print("\nMissing evidence:", ", ".join(f"{k[1]}:{r}" for k, r in missing))


if __name__ == "__main__":
    if len(sys.argv) < 2:
        sys.exit(__doc__)
    main(sys.argv[1:])
