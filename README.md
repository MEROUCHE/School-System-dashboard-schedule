# Lycée School Administration

Single repository for the lycée administration system: a Spring Boot backend, a React frontend, local and production Docker Compose stacks, database backup scripts and documentation assets.

## Repository layout

| Path | Purpose |
|---|---|
| `backend/` | Spring Boot 4 / Java 21 application, Flyway migrations, tests and `Dockerfile` |
| `frontend/` | React 19 / Vite application, `Dockerfile` and `nginx.conf` |
| `docs/` | SRS, diagrams and screenshots (existing screenshots currently live in `docs/screenshots/`) |
| `scripts/` | Database backup/restore and Administrator password reset scripts |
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
| `ADMIN_USERNAME` | — | Initial Administrator login, used only while `app_user` is empty |
| `ADMIN_INITIAL_PASSWORD` | — | Temporary Administrator password, used only while `app_user` is empty; forced change at first login. Remove it from `.env` after the account exists if desired; the app still starts |
| `SESSION_COOKIE_SECURE` | `true` | `false` for local HTTP development; `true` behind HTTPS/production |
| `SWAGGER_ENABLED` | `true` | Enables Swagger/OpenAPI; production compose sets `false` unless overridden |
| `APP_DOMAIN` | placeholder | Production domain used by Caddy |
| `ACME_EMAIL` | placeholder | Production ACME contact email used by Caddy |

Never commit `.env`, paste its values into logs or pass `ADMIN_INITIAL_PASSWORD` on a command line.

### Administrator bootstrap and password

- On startup, if `app_user` has no rows, the backend creates one enabled `ADMIN` from `ADMIN_USERNAME` and `ADMIN_INITIAL_PASSWORD`, storing only a bcrypt hash. The values are never logged.
- The initial password must be 12–128 characters with uppercase, lowercase, digit and symbol, without whitespace, and must not contain the username (case-insensitive). Missing or weak values fail startup with an error naming the variable, never the value. Correct the value in `.env` and restart the backend if this happens.
- If an account already exists, bootstrap is skipped: existing credentials are never overwritten, and `ADMIN_INITIAL_PASSWORD` may be removed from `.env`.
- At first login the Administrator must set a new password before using protected pages or APIs.
- Five consecutive failed logins lock the account for 15 minutes; a successful login clears the failure count. From the fifth failed attempt onward, the API returns `401 ACCOUNT_LOCKED` and the login page shows a clear temporary-lock message for 15 minutes instead of “invalid username or password”. Logout invalidates the session immediately.

To reset a forgotten password from the server, run from Git Bash/WSL with the local `db` service running:

```bash
bash scripts/reset-admin-password.sh <username>
```

The script prompts twice for a new temporary password without echo, sends it over stdin (not command-line arguments or environment), clears the lockout and failure count, and forces a password change at next login. The backend image is rebuilt if needed. Existing sessions are rejected on their next request after the reset; restarting the backend also drops them immediately:

```bash
docker compose restart backend
```

Swagger/OpenAPI (`/swagger-ui/**`, `/v3/api-docs/**`) requires an authenticated ADMIN session and can be disabled with `SWAGGER_ENABLED=false`. `/actuator/health` is public and returns no details.

### Authentication API and CSRF

The API exposes `GET /api/v1/auth/session`, `POST /api/v1/auth/login`, `POST /api/v1/auth/logout` and `POST /api/v1/auth/change-password`. Browser clients should call `GET /api/v1/auth/session` first (a 401 still issues the `XSRF-TOKEN` cookie) and send that cookie value in the `X-XSRF-TOKEN` header on every state-changing request. Session cookies are HttpOnly/SameSite=Lax with a 30-minute idle timeout; CSRF cookies are SameSite=Lax and Secure when session cookies are secure.

### Frontend authentication

- `/login` (P01) checks the session on load, shows field validation and clear error messages (including the temporary-lock message), and redirects already-authenticated users.
- Protected routes are guarded. Anonymous visits to a protected URL go to `/login` while preserving the intended internal destination (including query string and hash), and return there after sign-in. Unsafe redirect targets are ignored.
- Accounts flagged `mustChangePassword` are forced to `/change-password` after sign-in. The current password is verified, the same 12–128 character policy is checked on the client and server, and a successful change signs the session out and returns to `/login` with a success notice; the intended destination is preserved through the forced change.
- The authenticated app shell shows the signed-in Administrator in the top-right account menu with Logout. Logout invalidates the server session immediately. Global 401 responses clear cached data and show a session-expired notice; 403 responses show an access-denied or expired-security-token notice, and `PASSWORD_CHANGE_REQUIRED` sends the user to `/change-password`.
- The frontend API client sends same-origin credentials, reads the `XSRF-TOKEN` cookie and attaches it as `X-XSRF-TOKEN` on every non-safe request; if the cookie is missing it first obtains one from `GET /api/v1/auth/session`.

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

`AuthIntegrationTest` enumerates every protected API route to verify anonymous requests get `401` and non-ADMIN roles get `403` without data, exercises the seeded Administrator first-login/password-change/logout lifecycle, and proves state-changing requests without a valid CSRF token return `403` without changing data.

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

> **Do not start or deploy the production stack yet.** The P1 authentication exit gate is complete (P1-2 backend authentication, P1-3 frontend login/route guard/forced password change/shell, and P1-4 authentication integration tests are Done), but remaining V1 functionality and release gates (`P8-1`–`P8-8`) are not. `compose.prod.yaml` is provided and validated as configuration only; it has not been deployed.

Before any future production use, set a real `APP_DOMAIN` and `ACME_EMAIL` in `.env`. To validate the configuration without starting it:

```bash
docker compose -f compose.prod.yaml config
```

## Git history

The root repository preserves the original backend commit history and imports the frontend with a one-commit baseline through `git subtree`.
