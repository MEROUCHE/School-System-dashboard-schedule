#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

if [[ ! -f .env ]]; then
  echo "Missing .env at $ROOT/.env" >&2
  exit 1
fi

set -a
# shellcheck disable=SC1091
source .env
set +a

DB_NAME="${DB_NAME:-school}"
DB_USER="${DB_USER:-school}"
BACKUP_DIR="$ROOT/backups"
STAMP="$(date +%Y%m%d_%H%M%S)"
OUT="$BACKUP_DIR/${DB_NAME}_${STAMP}.dump"

mkdir -p "$BACKUP_DIR"

if ! docker compose -f compose.yaml ps --status running --services | grep -qx "db"; then
  echo "The local database service is not running. Start it with: docker compose up -d db" >&2
  exit 1
fi

docker compose -f compose.yaml exec -T db pg_dump -U "$DB_USER" -d "$DB_NAME" -Fc > "$OUT"
echo "Database backup written to $OUT"
