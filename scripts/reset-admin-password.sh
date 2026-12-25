#!/usr/bin/env bash
set -euo pipefail

# Server-side reset for a forgotten Administrator password.
# Prompts without echo, sends the username and temporary password over stdin
# (never command-line arguments or environment variables), clears any login
# lockout and forces a password change at the next login.

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

if [[ $# -ne 1 || -z "${1// /}" ]]; then
  echo "Usage: $0 <username>" >&2
  exit 1
fi

if [[ ! -f .env ]]; then
  echo "Missing .env at $ROOT/.env" >&2
  exit 1
fi

if ! docker compose -f compose.yaml ps --status running --services | grep -qx "db"; then
  echo "The local database service is not running. Start it with: docker compose up -d db" >&2
  exit 1
fi

USERNAME="$1"
read -r -s -p "New temporary password: " NEW_PASSWORD
echo
read -r -s -p "Confirm new temporary password: " CONFIRM_PASSWORD
echo

if [[ -z "$NEW_PASSWORD" ]]; then
  echo "A new temporary password is required." >&2
  exit 1
fi

if [[ "$NEW_PASSWORD" != "$CONFIRM_PASSWORD" ]]; then
  echo "Passwords do not match." >&2
  exit 1
fi

printf '%s\n%s\n' "$USERNAME" "$NEW_PASSWORD" | \
  docker compose -f compose.yaml run --rm -T --no-deps --build --quiet-build backend --reset-admin-password

echo "Password reset complete. A password change is required at next login."
echo "If the backend is running, restart it to drop existing sessions: docker compose restart backend"
