# Lycée School Administration

Single repository for the lycée administration system: a Spring Boot backend, a React frontend, local and production Docker Compose stacks, database backup scripts and documentation assets.

## Repository layout

| Path | Purpose |
|---|---|
| `backend/` | Spring Boot 4 / Java 21 application, Flyway migrations, tests and `Dockerfile` |
| `frontend/` | React 19 / Vite application, `Dockerfile` and `nginx.conf` |
| `docs/` | SRS, diagrams and screenshots (existing screenshots currently live in `docs/screenshots/`) |
| `scripts/` | Database backup and restore scripts |
| `compose.yaml` | Local development stack: `db`, `backend`, `frontend` |
| `compose.prod.yaml` | Production stack: `db`, `backend`, `frontend`, `caddy` |
| `Caddyfile` | Caddy HTTPS reverse proxy for production |
| `.env.example` | Template for local environment variables; copy it to `.env` |
| `.gitattributes`, `.gitignore` | Line-ending rules and ignored local/build files |

## Prerequisites

- Docker Desktop with Docker Compose v2
- Git Bash or WSL for `scripts/*.sh`
- Optional for running outside Docker: JDK 21 and Node.js 24 / npm

## Environment configuration

Create the local environment file once:

```bash
cp .env.example .env
```

Then set the real values in `.env`. The file is ignored by Git and must never be committed.

| Variable | Default | Notes |
|---|---|---|
| `DB_NAME` | `school` | Database name |
| `DB_USER` | `school` | Database user |
| `DB_PASSWORD` | — | Must match the credentials of the existing database volume |
| `DB_VOLUME_NAME` | `highschool-system_postgres_data` | Existing Docker volume that holds the school data |
| `DB_PORT` | `5434` | Local host port for PostgreSQL; keeps the native PostgreSQL 18 service on 5432 untouched |
| `BACKEND_PORT` | `8080` | Local host port for the backend API |
| `FRONTEND_PORT` | `3000` | Local host port for the frontend |
| `APP_DOMAIN` | placeholder | Production domain used by Caddy |
| `ACME_EMAIL` | placeholder | Production ACME contact email used by Caddy |

### Existing database data

Both Compose files reference the existing Docker volume explicitly as an external volume named by `DB_VOLUME_NAME`. The Compose project name therefore does not create a new empty volume.

- The volume must already exist before running Compose.
- The original stopped `school-postgres` container is not managed by this repository and should be left untouched.
- The local and production stacks share the same database volume. Run only one of them at a time.
- Never run `docker compose down -v`, `docker volume rm` or any other volume-deleting command. Take a backup with `scripts/backup-db.sh` first.

## Local development

Start the full stack:

```bash
docker compose up --build -d
docker compose ps
```

| Service | URL / address |
|---|---|
| Frontend | http://127.0.0.1:3000 |
| Frontend API proxy | http://127.0.0.1:3000/api/... → `backend:8080` |
| Backend API | http://127.0.0.1:8080/api/v1/... |
| PostgreSQL from the host | `127.0.0.1:5434` (user/database from `.env`) |

All local ports are bound to `127.0.0.1` only.

Useful commands:

```bash
docker compose logs -f backend
docker compose ps
docker compose down          # stops and removes containers; keeps the database volume
docker compose up --build -d
```

Do not add `-v` to `docker compose down`.

### Running checks on the host

Backend tests (uses Testcontainers, so Docker must be running):

```bash
cd backend
./mvnw test        # Windows: .\mvnw.cmd test
```

Frontend build and lint:

```bash
cd frontend
npm ci
npm run build
npm run lint
```

For host development, run the backend with `DB_HOST=localhost`, `DB_PORT=5434` and the database credentials from `.env`. Vite proxies `/api` to `http://localhost:8080` and the frontend uses `/api/v1` by default (`VITE_API_BASE` can override it).

## Database backup and restore

Run the scripts from Git Bash or WSL. Backups are written to `backups/`, which is ignored by Git. The local `db` service must be running.

```bash
bash scripts/backup-db.sh
```

This creates `backups/school_<timestamp>.dump` using `pg_dump -Fc`.

To restore a dump:

```bash
bash scripts/restore-db.sh backups/school_<timestamp>.dump
```

The restore script asks for explicit confirmation, takes a safety backup first, stops `backend` and `frontend` to release database connections, and restores with `pg_restore --clean --if-exists --no-owner`. Start the stack again with `docker compose up -d` when it finishes.

## Production stack

`compose.prod.yaml` runs `db`, `backend`, `frontend` and `caddy`. Only `caddy` publishes ports (80 and 443); the database and application services stay on the internal Docker network. Caddy terminates HTTPS for `APP_DOMAIN` and proxies to the frontend nginx container, which proxies `/api/` to the backend.

> **Do not start or deploy the production stack until authentication/login is implemented.** The application currently has no login or authorization. `compose.prod.yaml` is provided and validated as configuration only; it has not been deployed.

Before any future production use, set a real `APP_DOMAIN` and `ACME_EMAIL` in `.env`. To validate the configuration without starting it:

```bash
docker compose -f compose.prod.yaml config
```

## Git history

The root repository preserves the original backend commit history and imports the frontend with a one-commit baseline through `git subtree`.
