#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

if [[ $# -ne 1 ]]; then
  echo "Usage: $0 backups/<file>.dump" >&2
  exit 1
fi

FILE="$1"
if [[ ! -f "$FILE" ]]; then
  echo "Backup file not found: $FILE" >&2
  exit 1
fi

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

echo "This will replace the data in database '$DB_NAME' with $FILE."
read -r -p "Type 'restore' to continue: " CONFIRM
if [[ "$CONFIRM" != "restore" ]]; then
  echo "Restore cancelled."
  exit 1
fi

if ! docker compose -f compose.yaml ps --status running --services | grep -qx "db"; then
  echo "The local database service is not running. Start it with: docker compose up -d db" >&2
  exit 1
fi

echo "Creating a safety backup first..."
"$ROOT/scripts/backup-db.sh"

echo "Stopping backend and frontend to release database connections..."
docker compose -f compose.yaml stop backend frontend >/dev/null 2>&1 || true

echo "Restoring $FILE ..."
docker compose -f compose.yaml exec -T db pg_restore -U "$DB_USER" -d "$DB_NAME" --clean --if-exists --no-owner < "$FILE"

echo "Restore complete. Start the stack again with: docker compose up -d"
