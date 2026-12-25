# Implementation roadmap — status tracker

Comparison of the design roadmap (`docs/design.md`, Section 15) with the current code on `main` at commit `f55e578` plus the P0 prototype/decision-lock work and frontend weekly-limit fixes on `feature/p0-3-decision-lock` (`9f5c989`, `1789447`), checked on 25 December 2026. P1-2 backend authentication, P1-3 frontend login and P1-4 authentication integration tests are recorded on `feature/p1-2-auth-backend` (not merged or pushed). The code itself was inspected; Appendix A of the design was used as a cross-check. No application code, schema or data was changed to create or update this file.

## Status values

- **Done** — implemented in the current code and meets the roadmap item.
- **Partial** — some implementation exists, but a listed target gap or exit-gate condition remains.
- **To do** — no implementation exists yet, or only dormant schema objects exist without services, APIs or pages.

## Current position and gates

- **Global next task:** `P2-6` — Time slots: add `enabled`, list/update API, P16 Sunday–Thursday × 7 grid page, enable/disable restrictions and summary counts. The P1 exit gate is met (`P1-2`, `P1-3` and `P1-4` are Done); `P1-5` and `P1-7` remain Partial follow-ups.
- **Hard deployment gate:** `P1-2`, `P1-3` and `P1-4` (login, session, ADMIN guard and authentication tests) are **Done**, so the authentication deployment gate is met. Production exposure still requires the remaining release gates (`P8-1`–`P8-8`; `P8-8` also depends on `P1-2`, `P1-3`, `P1-4` and `P8-1`–`P8-7`). `compose.prod.yaml` and `Caddyfile` are configuration only and have not been deployed.
- **Sequence reality:** the current code contains partial P2–P4 work built ahead of P1 (P0 is now done in the throwaway prototype and documentation). Those items stay **Partial** until the target gaps are closed; they are not counted as phase completion. See [Differences from the design](#differences-from-the-design).

## Summary

| Phase | Scope | Status | Tasks (Done / Partial / To do) | Depends on | Next task |
|---|---|---|---|---|---|
| **P0** | Solver prototype and decision lock | Done | 3 / 0 / 0 | — | — (phase complete) |
| **P1** | Platform and access | Partial | 5 / 2 / 0 | P0 | — (exit gate complete; `P1-5`/`P1-7` Partial follow-ups) |
| **P2** | Academic setup | Partial | 2 / 2 / 3 | P1; P0 for settings shape | `P2-6` (time slots) |
| **P3** | Curriculum and staffing | Partial | 3 / 1 / 4 | P2 | `P3-2` (year-scoped curriculum) |
| **P4** | Students and enrollment | Partial | 2 / 1 / 2 | P2, P3 (classes) | `P4-4` (database invariants) |
| **P5** | Timetabling engine and workspace | To do | 0 / 0 / 9 | P0, P2, P3 | `P5-1` (scheduling migration) |
| **P6** | Publish, replace and history | To do | 0 / 0 / 4 | P5 | `P6-1` (publish gate) |
| **P7** | Overview and absences | To do | 0 / 0 / 3 | P4, P6 | `P7-1` (Overview) |
| **P8** | Hardening and V1 release | Partial | 0 / 1 / 7 | P1–P7 | `P8-1` (acceptance run) |
| **L1** | Grades (Later) | To do | 0 / 0 / 2 | P8; grading rules agreed | `L1-1` |
| **L2** | Teacher/student access (Later) | To do | 0 / 0 / 2 | P8; permission design | `L2-1` |
| **L3** | Half groups (Later) | To do | 0 / 0 / 1 | P8; V1 timetabling model stable | `L3-1` |
| **L4** | 4-hour lab blocks (Later) | To do | 0 / 0 / 1 | P8; L3 or an agreed block model | `L4-1` |
| | **V1 subtotal (P0–P8)** | | **15 / 7 / 32** | | `P2-6` |
| | **Later subtotal (L1–L4)** | | **0 / 0 / 6** | | after P8 |

Next task per phase is the first unfinished task in dependency order once that phase's prerequisites are satisfied. `Done` means the design's exit-gate evidence exists; it is not a judgement that the code is complete for future phases.

---

## P0 · Solver prototype and decision lock

- **Phase status:** Done — 3 Done / 0 Partial / 0 To do
- **Depends on:** none
- **Next task:** — (phase complete; next global task is `P2-6`)
- **Exit gate:** a full instance and a deliberately impossible instance both behave correctly; the team accepts the constraint model and scoring hooks before production scheduling work starts.

| Status | ID | Task | Depends on | Notes / evidence |
|---|---|---|---|---|
| Done | `P0-1` | Build the throwaway Timefold prototype scaffold with a small fictional dataset (2–3 classes, curriculum, teachers, unavailability, rooms, enabled slots) and a domain model ready for Section 7.3 | — | Standalone `prototype/solver-p0/` Maven project, independent of the app: Timefold Solver 2.9.0, Java 21 compile target on JDK 25, fictional Section 11 dataset (2 classes, 4 teachers, 20 lesson occurrences, shared teachers and one shared lab), 17 tests pass, 2 s CLI smoke run 20/20 placed in 2169 ms. No Section 7.3 rule in P0-1 (smoke-only placeholders); see `prototype/solver-p0/README.md` and `REPORT.md`. Committed as `ced0e3b` on `feature/p0-1-solver-prototype`, not pushed. |
| Done | `P0-2` | Implement hard constraints H-01–H-09 and soft rules S-01–S-04 with the configurable four-weight model; independent validation/evaluation, partial-solution reasons, weight experiments, benchmarks and HTML report | `P0-1` | Current evidence (Sport 2h/28 periods, hard H-09, four weights): 66 tests pass; 4-class 112/112 placed at 5 s `0hard/0medium/-243soft`; 20-class 560/560 placed at 120 s `0hard/0medium/-1694soft` (58 grids in HTML report); impossible daily-limit 17/20 `0hard/-3medium/-4soft` with 3 `DAILY_LIMIT` reasons; independent evaluator MATCH and hard rules PASS. Earlier P0-2 runs (30 h/class, S-05 soft weekly warning, 51 tests) were explicitly superseded (see `REPORT.md` Section 6.4). Evidence in `prototype/solver-p0/README.md` and `REPORT.md` Sections 1–7; commits on the P0-2 branch include `f31ffe6`, `268c229`, `af182d4`. |
| Done | `P0-3` | Review and lock the constraint model, scoring hooks and decision log; resolve domain-shaping open questions (thresholds and weights may remain configurable) | `P0-2` | **P0 exit gate accepted.** Branch `feature/p0-3-decision-lock`: `docs/design.md` v1.1 (Section 1.6 D15–D21, Section 17 resolved Q-03/Q-04/Q-06/Q-21 and open Q-23/Q-24), `REPORT.md` Section 10, `README.md`, regenerated `docs/design.pdf`. Approved: atomic `Placement`; medium `-1` completeness with H-10 publish gate; S-01/S-02 gaps strictly between first/last lesson per day (no lunch); S-04 `occurrenceCount - 1`; S-03 current `(periodNo - 1)` retained with threshold 2.5/formula open for school confirmation; four positive provisional/configurable weights 10/6/4/3; weekly hard limit 1–35 default 16 with per-teacher override (Q-01 approval metadata open); pre-solve capacity/shortage reporting + projected-load warning; six unplaced-reason categories; `@PlanningPin` + TS-08 readiness; solve time 1–600 s default 120 s, background + Stop keeping best result; review notes "none yet" and review open; demo seed rebalancing approved only as a later task (7 teachers, 11 unstaffed offerings, 67 excess periods; alternative overrides) with no DB/seed change and exact SQL/diff approval required. Related frontend projected-load warning already committed separately (`1789447`, following `9f5c989`); no P0-3 app/schema/DB/compose changes. |

---

## P1 · Platform and access

- **Phase status:** Partial — 5 Done / 2 Partial / 0 To do; **P1 exit gate met**
- **Depends on:** P0
- **Next task:** — (P1 exit gate complete; `P1-5` error envelope and `P1-7` i18n/RTL remain Partial follow-ups)
- **Exit gate:** unauthenticated users cannot reach any data; the seeded Administrator can log in and out; tests, lint and build pass.
- **Deployment rule:** `P1-2`, `P1-3` and `P1-4` must be Done before any deployment. Do not start `compose.prod.yaml`.

| Status | ID | Task | Depends on | Notes / evidence |
|---|---|---|---|---|
| Done | `P1-1` | Local Docker Compose stack (db, backend, frontend), PostgreSQL, Nginx proxy and Flyway baseline | — | `compose.yaml`, Dockerfiles, Nginx proxy config and Flyway `V1__init.sql` exist; local stack was verified earlier. |
| Done | `P1-2` | **Deployment blocker** — Authentication backend: `app_user` via the first forward Flyway migration, environment-seeded Administrator, password hashing, session cookie, CSRF, login/session/logout endpoints, deny-by-default ADMIN filter and 401/403 handling | `P0`, `P1-1` | Branch `feature/p1-2-auth-backend`: `V2__create_app_user.sql` (`app_user` with `must_change_password`, lockout fields, `password_changed_at`), Spring Security deny-by-default ADMIN filter, 30-minute HttpOnly/SameSite/Secure-configurable session cookie, `XSRF-TOKEN`/`X-XSRF-TOKEN` CSRF via cookie repository, `/api/v1/auth/session`, `/login`, `/logout`, `/change-password`, forced password change, 5-failure/15-minute lockout, server-side reset script, ADMIN-only Swagger, public `/actuator/health`, JSON 401/403 codes. Pre-migration backup `backups/school_20261225_123252.dump`; local DB migrated forward to V2; `mvnw test` 46/46 pass (29 existing tests adapted with authenticated fixtures + 17 auth/bootstrap/policy tests); isolated throwaway-PostgreSQL HTTP smoke test passed bootstrap, login/CSRF, forced change, logout, Secure-cookie, restart-without-bootstrap-env and non-web reset-mode checks; local Compose backend restart awaits a stronger local `.env` bootstrap password. |
| Done | `P1-3` | **Deployment blocker** — Login page P01 at `/login`, route guard, redirect behaviour, authenticated app shell and Logout | `P1-2` | Branch `feature/p1-2-auth-backend`: `/login` P01 with field validation, clear invalid-credentials and temporary-lock messages (`ACCOUNT_LOCKED` on the 5th failure and while locked); session probe and auth state in `AuthProvider`; `RequireAuth` guards protected routes, preserves the intended internal destination and redirects forced `mustChangePassword` sessions to `/change-password`; password change validates the client policy, signs the session out and returns to `/login` with a success notice while preserving the intended destination; API client sends credentials and `X-XSRF-TOKEN` from the cookie (obtaining a missing cookie via `GET /auth/session`), handles 401 session expiry, 403 access-denied/security-token notices and `PASSWORD_CHANGE_REQUIRED`; authenticated `AppShell` shows the Administrator account menu with Logout. `mvnw test` 46/46 pass; `npm run lint` and `npm run build` pass; browser-verified against an isolated temporary PostgreSQL/backend with a throwaway temporary account (never the user's Administrator): anonymous redirect/deep-link return, validation, wrong password, 5th/6th lockout message and correct password while locked, forced password change, password update and re-login, logout, reload session persistence, session-expiry 401 and `PASSWORD_CHANGE_REQUIRED` 403. Temporary services removed. Local Compose backend still awaits a compliant `.env` bootstrap password (not printed). |
| Done | `P1-4` | **Deployment blocker** — Authentication integration tests: unauthenticated requests cannot reach any data; seeded Administrator can log in/out; CSRF and role guard; existing API tests authenticated without weakening the guard | `P1-2`, `P1-3` | Branch `feature/p1-2-auth-backend`: `AuthIntegrationTest` now enumerates every protected API endpoint and verifies anonymous requests get `401 UNAUTHENTICATED` and TEACHER/STUDENT principals get `403 FORBIDDEN` without data; covers the seeded Administrator first-login/forced-change/password-update/fresh-login/all-collection-access/logout/old-session-401 lifecycle; reject missing/invalid CSRF on a real data mutation with `403 CSRF_INVALID` and no change, then succeeds with a valid token; retains bootstrap/lockout/reset/session-invalidation/Swagger/health tests and the 29 existing API tests via authenticated fixtures without weakening production security. `mvnw test` 50/50 pass (29 existing + 21 auth/bootstrap/policy); frontend `npm run lint` and `npm run build` pass; full-stack browser journey verified against an isolated throwaway PostgreSQL/backend and temporary Administrator account (never the local Administrator): anonymous deep-link redirect with intended destination, first-login forced password change, success notice, re-login to intended page, authenticated shell/data API, reload session persistence, logout, old-session 401 and protected-route redirect. Temporary services removed; no merge, push or production deployment. |
| Partial | `P1-5` | Align errors to the Section 14.2 envelope: stable `code`, `fieldErrors`, `traceId`, explicit 401/403/422/503 mapping and safe details | `P1-1`; `P1-2` for auth errors | Auth exceptions and security filter errors now return `code`, `fieldErrors`, `traceId` and JSON 401/403; `GlobalExceptionHandler` still returns Spring `ProblemDetail` with an `errors` list for general 400/404/409/500 and has no 422/503 mapping. |
| Done | `P1-6` | Health endpoint | `P1-1` | `spring-boot-starter-actuator`; `/actuator/health` is public, exposes only health status with no details (`management.endpoint.health.show-details=never`), and is covered by `AuthIntegrationTest`. |
| Partial | `P1-7` | App shell and i18n scaffold: authenticated shell/navigation, text loaded from message resources, RTL-ready logical layout | `P1-3` | Authenticated shell/navigation, account menu and global auth notices now exist (`P1-3`), alongside shared components and a central `frontend/src/lib/strings.js`; no message-resource keys or RTL layout pass. |

---

## P2 · Academic setup

- **Phase status:** Partial — 2 Done / 2 Partial / 3 To do
- **Depends on:** P1; P0 for solver-settings shape
- **Next task:** `P2-6` (time slots); `P2-5` (year selector) is also needed before `P3-2`
- **Exit gate:** reference data can be created and maintained; invalid limits rejected consistently; delete restrictions work.

| Status | ID | Task | Depends on | Notes / evidence |
|---|---|---|---|---|
| Done | `P2-1` | Academic years CRUD and validation (label unique and max 20, end date after start date) | — | Backend and `AcademicYearsPage` exist; covered by `LookupResourcesIntegrationTest`. Built ahead of P1/P0. |
| Done | `P2-2` | Levels, streams and subjects CRUD with validation (order number ≥ 1, unique codes, length limits) | — | Backend and setup pages exist; covered by `LookupResourcesIntegrationTest` and `CurriculumIntegrationTest` (referenced subject delete). Built ahead of P1/P0. |
| Partial | `P2-3` | Rooms CRUD with informational capacity and a controlled room-type list | — | CRUD page/API and informational capacity exist. `rooms.room_type` is free-text `VARCHAR(30)`; controlled list and final values pending Q-09. |
| Partial | `P2-4` | Reference-data delete restrictions with exact user-facing reasons | `P2-1`, `P2-2`, `P2-3` | Database foreign keys reject referenced rows and the API returns 409, but the message is the generic integrity detail. Target-specific rules (curriculum vs assignments, lessons, absences) and exact reason text are not implemented. |
| To do | `P2-5` | Top-bar academic-year selector, defaulting to the latest academic year, propagated to all year-scoped pages | `P1-3` | No year selector in the shell. Backend services use a default “latest start date” resolver; pages do not consistently share one selected year. Confirm empty-state behaviour (Q-17). |
| To do | `P2-6` | Time slots: add `enabled`, list/update API, P16 Sunday–Thursday × 7 grid page, enable/disable restrictions and summary counts | `P1-2` (first forward migration) | `V1__init.sql` seeds 35 slots (5 days × 7 periods) but has no `enabled` column, API or page. Disable rule depends on placed lessons existing in P5. |
| To do | `P2-7` | Solver settings singleton: schema, validation, read/update API, P17 page and readiness failure when absent | `P0-3`, `P1-2` | No `solver_settings` table, API or page. P0-3 locked the shape: four provisional configurable positive weights (working defaults 10/6/4/3), global hard weekly limit 1–35 (default 16), positive heavy threshold (2.5 provisional, Q-02 open), solve time 1–600 s (default 120 s). Q-01 approval metadata and Q-05 heavy formula remain open. |

---

## P3 · Curriculum and staffing

- **Phase status:** Partial — 3 Done / 1 Partial / 4 To do
- **Depends on:** P2
- **Next task:** `P3-2` (year-scoped curriculum)
- **Exit gate:** staffing coverage and teacher `weeklyHours`/`classesCount` match hand calculations for a test year; assignment and specialty constraints are enforced.

| Status | ID | Task | Depends on | Notes / evidence |
|---|---|---|---|---|
| Partial | `P3-1` | Baseline curriculum CRUD: coefficient, weekly hours, positive and duplicate validation, total-hours display | `P2-1`, `P2-2` | Backend and `CurriculumPage` exist. Gaps: no `academic_year_id`, no `required_room_type`, uniqueness is `(level_id, stream_id, subject_id)`, and the page compares totals with a fixed 35 (`max={35}`) instead of enabled slots. |
| To do | `P3-2` | Year-scoped curriculum: add `academic_year_id` and optional `required_room_type`; uniqueness per year + level + stream + subject; year filter; compare total hours with enabled slots; delete restrictions | `P2-3`, `P2-5`, `P2-6` | Forward migration with year backfill required. Room types pending Q-09; delete rules pending Q-07. |
| Done | `P3-3` | Classes CRUD and P05/P06 baseline: academic year, level, stream, optional home room, nullable capacity (“Unlimited”), filters; class detail Overview, Students and Staffing tabs | `P2-1`, `P2-2`, `P2-3` | Backend and pages exist; covered by `SchoolClassIntegrationTest` and `StaffingContractIntegrationTest`. “Home room required for solving” is a readiness warning to add in P5. |
| Done | `P3-4` | Teachers CRUD: single specialty, optional daily limit 1–7, derived weekly hours and classes count for a selected/effective year | `P2-2` | Backend and `TeachersPage` exist; year-scoped load tested in `StaffingContractIntegrationTest`. Unavailability grid is missing (P3-5). |
| To do | `P3-5` | Teacher unavailability: target unavailable-slot semantics, migration from baseline `teacher_availability`, API and grid in Teacher detail | `P2-6`, `P3-4`, `P1-2` | `teacher_availability(id, teacher_id, time_slot_id, available)` exists only in schema with no API, page or solver use. Target shape is unavailable slots with composite key; no row means available. |
| Done | `P3-6` | Teaching assignments baseline: assign/change/remove teacher; teacher must match subject, one assignment per class-subject, subject must be in class curriculum; staffing rows and teacher load | `P3-1`, `P3-3`, `P3-4` | Backend and Class Staffing tab exist; covered by `EnrollmentAndAssignmentIntegrationTest` and `StaffingContractIntegrationTest`. Changes update the row in place; versioning is missing (P3-7). |
| To do | `P3-7` | Versioned teaching assignments: `active`, `created_at`, `ended_at`, partial unique ACTIVE per class-subject, new version on teacher change, old lessons keep old assignment, F20 staleness | `P3-6`, `P1-2` | Baseline table has a hard `UNIQUE(class_id, subject_id)` and no version fields. Forward migration and backfill required. |
| To do | `P3-8` | Staffing weekly-limit enforcement and shortage diagnostics: configurable global hard weekly limit (default 16, 1–35) and optional per-teacher override, remove hard-coded frontend limit, pre-solve per-subject capacity/shortage reporting (subject + missing periods) and projected-load assignment warning | `P0-3`, `P2-7`, `P3-6` | Frontend now hard-codes `WEEKLY_HOURS_LIMIT = 16` with `>` and warns when projected load `weeklyHours + assignedHours > 16` (`AssignTeacherDialog.jsx`, strings; commits `9f5c989`, `1789447`). Still missing: configurable global limit/override sourced from data, H-09 enforcement, and backend per-subject shortage diagnostics. Target is a hard limit (D02, D19), never a soft warning; Q-01 approval metadata remains open. |

---

## P4 · Students and enrollment

- **Phase status:** Partial — 2 Done / 1 Partial / 2 To do
- **Depends on:** P2, P3 (classes)
- **Next task:** `P4-4` (database invariants)
- **Exit gate:** active-enrollment and capacity edge cases pass, including concurrent requests; roster and `activeClass` always agree with stored records.

| Status | ID | Task | Depends on | Notes / evidence |
|---|---|---|---|---|
| Done | `P4-1` | Students backend CRUD and page baseline: search, pagination, birth-date validation, active class and class/status filters on the API | — | Backend and `StudentsPage` exist; covered by `TeacherAndStudentIntegrationTest` and `StaffingContractIntegrationTest`. Target page filters and history drawer are missing (P4-3). |
| Done | `P4-2` | Enrollment operations baseline: Enroll student dialog, status changes (ACTIVE, PASSED, REPEATED, LEFT), removal, class roster; service checks duplicate class enrollment, one ACTIVE per year and finite capacity | `P3-3`, `P4-1` | P06a–P06c exist and are tested by `EnrollmentAndAssignmentIntegrationTest`. Checks are service-level only; absence-aware delete arrives in P7. |
| Partial | `P4-3` | Students page target elements: year, status and active-class filters, “No active class”, student detail drawer with enrollment history and absence-history link | `P4-1`, `P4-2` | API filters exist, but the page lacks the target filter controls and enrollment-history drawer. Absence history waits for P7. |
| To do | `P4-4` | Database invariants: add `enrollments.academic_year_id` with backfill, composite FK to class/year, partial unique index for one ACTIVE per student per year, constraint violations mapped to 409, student/class immutable on update | `P4-2`, `P1-2` | `V1__init.sql` has only `UNIQUE(student_id, class_id)` and no academic-year column. `EnrollmentService.update` currently allows changing student and class. Pre-check existing data for duplicate active enrollments before creating the index. |
| To do | `P4-5` | Concurrency-safe capacity: lock the class row when enrolling or reactivating, concurrent request tests, consistent roster and active class | `P4-4` | Capacity count is a read-then-write check in `EnrollmentService`; no locking or concurrency test exists. |

---

## P5 · Timetabling engine and workspace

- **Phase status:** To do — 0 Done / 0 Partial / 9 To do
- **Depends on:** P0, P2 (settings/time slots), P3
- **Next task:** `P5-1` (scheduling migration)
- **Exit gate:** a full timetable and a partial draft can be generated from real setup data; manual edits enforce hard rules; locks hold across re-solve; score and reasons are saved.

| Status | ID | Task | Depends on | Notes / evidence |
|---|---|---|---|---|
| To do | `P5-1` | Forward migration for scheduling: timetable lineage/timestamps/version, lesson `unplaced_reason`, placement/lock/reason checks, partial unique placed index, `timetable_score` | `P1-2`, `P2-7`, `P3-7` | Baseline `timetables`/`lessons` exist but lack the target fields and constraints. Do not edit `V1__init.sql`; use a new migration. |
| To do | `P5-2` | Draft lifecycle API and P07 page: create with validity prefilled from the academic year (blank `valid_to` = year end), list/filter, detail, edit, delete; generate lesson occurrences from curriculum and weekly hours | `P5-1`, `P2-5`, `P3-2`, `P3-7` | No timetable controller, service or page exists. |
| To do | `P5-3` | Readiness checks TS-01–TS-10 and blocking readiness errors before generation | `P5-2`, `P2-7`, `P3-5`, `P3-8` | Includes missing solver settings, missing home room, unstaffed curriculum, stale assignments and slot availability. |
| To do | `P5-4` | Timefold adapter, problem snapshot, hard constraints H-01–H-09, soft rules S-01–S-04 with four configurable weights, async background solve run with configurable 1–600 s budget (default 120 s) and Stop keeping best result, edit lock and lock release | `P0-3`, `P5-3` | No Timefold dependency or solver adapter in `backend/pom.xml` or source. P0-3 locked the model: atomic `Placement`, medium `-1` completeness, four weights, six unplaced-reason categories, `@PlanningPin` locks with TS-08 readiness; S-03 threshold/formula remain open. Every run must release the draft lock on completion, stop, failure or interruption; server-side backend smoke test needed for Timefold starter/Jackson alignment. |
| To do | `P5-5` | Persist timetable score and diagnostics with criteria and settings snapshot; score and staffing/unplaced diagnostics panel in workspace | `P5-1`, `P5-4` | `timetable_score` does not exist in the baseline schema. |
| To do | `P5-6` | Partial drafts and unplaced lessons with reasons; solver failure handling; no false completion | `P5-4`, `P5-5` | Depends on `unplaced_reason` and score persistence. |
| To do | `P5-7` | P08 workspace grid: By class / By teacher / By room, Sunday–Thursday × 7, lesson cards with lock icon, unplaced panel, read-only Published/Archived views | `P5-2`, `P5-5` | No `/timetables` or `/timetables/:id` route in `frontend/src/App.jsx`. |
| To do | `P5-8` | Manual edits: move/place/unplace validation against hard rules, unlock-before-move, lock/unlock, stale-draft detection and refresh, optimistic concurrency, immediate re-score | `P5-5`, `P5-7` | Reuses solver validation and scoring hooks; no implementation exists. |
| To do | `P5-9` | Solver and workspace tests: hard/soft rules, locks hold across re-solve, partial outcomes, configured background solve/stop budget, manual-edit rejections | `P5-4`, `P5-5`, `P5-6`, `P5-7`, `P5-8` | Exit-gate evidence for P5. |

---

## P6 · Publish, replace and history

- **Phase status:** To do — 0 Done / 0 Partial / 4 To do
- **Depends on:** P5
- **Next task:** `P6-1` (publish gate)
- **Exit gate:** published dates never overlap under normal and concurrent tests; replacing ends and archives the old timetable; published and archived records cannot be edited directly.

| Status | ID | Task | Depends on | Notes / evidence |
|---|---|---|---|---|
| To do | `P6-1` | Publish gate service, API and UI: complete unplaced-free draft, valid dates, confirmation when replacing; disabled Publish with blocking reasons for partial drafts | `P5-9` | No publish endpoint or action exists. |
| To do | `P6-2` | Replacement transaction: end and archive the old timetable and publish the new one atomically; use and test the `no_overlapping_published` exclusion constraint under normal and concurrent requests | `P6-1` | The EXCLUDE constraint already exists in `V1__init.sql` on `timetables`, but no service uses it. |
| To do | `P6-3` | Immutable history: read-only enforcement for Published/Archived, archive browsing, “Edit as new draft” with `derived_from_id`, score snapshots unaffected by later settings changes | `P6-2`, `P5-8` | No lifecycle services or pages; `derived_from_id`, `published_at`, `archived_at`, `version` are not yet in schema. |
| To do | `P6-4` | Publish, replace, archive and concurrency test suite | `P6-2`, `P6-3` | Exit-gate evidence for P6. |

---

## P7 · Overview and absences

- **Phase status:** To do — 0 Done / 0 Partial / 3 To do
- **Depends on:** P4, P6
- **Next task:** `P7-1` (Overview)
- **Exit gate:** Overview matches source data; absences can be recorded, edited and deleted only for eligible lessons, dates and enrollments; an enrollment with absences cannot be deleted.

| Status | ID | Task | Depends on | Notes / evidence |
|---|---|---|---|---|
| To do | `P7-1` | Year-scoped Overview backend aggregation and P02 page replacing the placeholder: KPI tiles, timetable status, warnings, readiness alerts, quick links | `P3-8`, `P4-4`, `P5-9`, `P6-4` | `frontend/src/features/overview/OverviewPage.jsx` only shows “This page will be built in the next phases.” No backend aggregation exists. |
| To do | `P7-2` | Absence management: schema/forward migration, eligibility queries over placed Published/Archived lessons, duplicate protection, create/edit/delete API and P09 page with JUSTIFIED/UNJUSTIFIED status, optional note and audit fields | `P4-4`, `P5-1`, `P6-3` | No `absence` table, API or page. Eligibility rejects lessons/dates outside validity, weekday mismatch and non-active enrollments. |
| To do | `P7-3` | Absence-aware enrollment deletion (block with suggestion to change status), Overview absence counts and tests | `P7-1`, `P7-2` | Depends on absence records and the Overview aggregates. |

---

## P8 · Hardening and V1 release

- **Phase status:** Partial — 0 Done / 1 Partial / 7 To do
- **Depends on:** P1–P7
- **Next task:** `P8-1` (full acceptance run) once P0–P7 are complete
- **Exit gate:** all V1 acceptance criteria pass; no severity-1/2 defects open; rollback/restore path proven; **login verified before any production exposure**.

| Status | ID | Task | Depends on | Notes / evidence |
|---|---|---|---|---|
| To do | `P8-1` | Full acceptance run of AC-01–AC-50 through API and browser UI | All V1 phases P0–P7 | Acceptance criteria are defined in `docs/design.md` Section 16. |
| To do | `P8-2` | Security review: authentication, authorization, CSRF, session, secrets, dependency scan | `P1-4`, `P7-3` | Must be closed before `P8-8`. |
| To do | `P8-3` | Accessibility pass: keyboard, focus, contrast, labels, tables | `P7-3` | No accessibility audit recorded. |
| To do | `P8-4` | Performance and scale check on a realistic year dataset, including solver within the configured 1–600 s budget (default 120 s) with background execution and Stop | `P5-9`, `P7-3` | No performance evidence recorded. |
| Partial | `P8-5` | Backup and restore drill with evidence; runbook review | `P1-1` | `scripts/backup-db.sh`, `scripts/restore-db.sh` and README backup/restore instructions exist. A drill on a copy with recorded evidence is missing. Never run `docker compose down -v`. |
| To do | `P8-6` | Migration test on a copy of school data: duplicate pre-check for the active-enrollment unique index, year backfills, forward migrations from V1, Flyway checksum unchanged | `P3-2`, `P4-4`, `P5-1`, `P6-2`, `P7-2` | Required before release; do not touch the live volume for testing. |
| To do | `P8-7` | UAT with the school and sign-off; resolve or record answers to open questions Q-01–Q-24 (Q-03/Q-04/Q-06/Q-21 already resolved by P0-3) | `P8-1`, `P8-3`, `P8-6` | Assumptions AS-01–AS-12 stand only until school confirmation. P0-3 records review notes "none yet" (Q-23, review open) and demo seed details deferred pending exact SQL/diff approval (Q-24). |
| To do | `P8-8` | **Production deployment checklist and production exposure** | `P1-2`, `P1-3`, `P1-4`, `P8-1`-`P8-7` | **Do not deploy before the remaining V1 release gates are Done.** The P1 authentication gate (P1-2/P1-3/P1-4) is met; `compose.prod.yaml` and `Caddyfile` exist as configuration only. |

---

## Later phases (not part of V1 acceptance)

### L1 · Grades (Later)

- **Phase status:** To do — 0 Done / 0 Partial / 2 To do
- **Depends on:** P8 (V1 release); grading rules agreed
- **Next task:** `L1-1`

| Status | ID | Task | Depends on | Notes / evidence |
|---|---|---|---|---|
| To do | `L1-1` | Agree grading rules and write a separate design addendum | P8 | Not part of V1 acceptance. |
| To do | `L1-2` | Schema migration, APIs and pages for terms, assessments, grades and report views | `L1-1` | `terms`, `assessments` and `grades` exist in `V1__init.sql` only as dormant tables with no services, APIs or pages. Do not treat them as delivered. |

### L2 · Teacher/student access (Later)

- **Phase status:** To do — 0 Done / 0 Partial / 2 To do
- **Depends on:** P8; permission design
- **Next task:** `L2-1`

| Status | ID | Task | Depends on | Notes / evidence |
|---|---|---|---|---|
| To do | `L2-1` | Role model and scoped permission design for Teacher and Student access | P8 | V1 has only the Administrator role. |
| To do | `L2-2` | Scoped endpoints/pages and audit for Teacher/Student roles | `L2-1`, `P1-2` | No non-administrator identity or scoped routes exist. |

### L3 · Half groups (Later)

- **Phase status:** To do — 0 Done / 0 Partial / 1 To do
- **Depends on:** P8; V1 timetabling model stable
- **Next task:** `L3-1`

| Status | ID | Task | Depends on | Notes / evidence |
|---|---|---|---|---|
| To do | `L3-1` | Group entity and membership, group-aware lessons and solver/workspace changes | P8 (P5–P6 stable) | No group model exists. |

### L4 · 4-hour lab blocks (Later)

- **Phase status:** To do — 0 Done / 0 Partial / 1 To do
- **Depends on:** P8; L3 or an agreed block model
- **Next task:** `L4-1`

| Status | ID | Task | Depends on | Notes / evidence |
|---|---|---|---|---|
| To do | `L4-1` | Multi-period lab block model, block-aware room/teacher constraints and UI | `L3-1` or an agreed block model; P8 | No block model exists. |

---

## Differences from the design

These are the material differences between the design roadmap (`docs/design.md` Section 15 and Appendix A) and the current code, as of 25 December 2026, with P1-2 backend authentication, P1-3 frontend login and P1-4 authentication integration tests on `feature/p1-2-auth-backend`.

1. **The code was built in a different order from the design's critical path.** The design orders P0 → P1 → P2 → P3 → P5 → P6 → P7 → P8 and deliberately puts the solver prototype first “before pages and schema are frozen”. P0 (prototype and decision lock) is **Done**; P1-2 backend authentication, P1-3 frontend login/route guard, P1-4 authentication integration tests and P1-6 health are now **Done** on `feature/p1-2-auth-backend`, and the P1 authentication exit gate is met. The current app code also has partial P2–P4 (academic setup, curriculum, staffing, enrollment) built ahead of the rest of P1. The next task is `P2-6` (time slots); `P1-5` and `P1-7` remain Partial follow-ups.
2. **P0 rules exist only in the throwaway prototype; the decision lock is Done.** `P0-1`/`P0-2` add a standalone prototype under `prototype/solver-p0/` (scaffold, fictional 2/4/20-class and impossible datasets, atomic `Placement` model, H-01–H-09 and S-01–S-04, independent validator/evaluator, unplaced-reason analyzer, weight experiments, benchmarks and HTML report). `P0-3` accepted this model and scoring hooks in `docs/design.md` (D15–D21): atomic `Placement`, medium `-1` completeness with H-10 publish gate, S-01/S-02 gap measure strictly between first/last lesson per day, S-04 `occurrenceCount - 1`, S-03 current `(periodNo - 1)` retained (threshold 2.5/exact formula open for school confirmation), four positive provisional/configurable weights 10/6/4/3, six reason categories, `@PlanningPin` locks with TS-08 readiness, solve time 1–600 s default 120 s with background/Stop keeping best result, and hard weekly limit 1–35 default 16 with per-teacher override. The main app still has no Timefold dependency and no scheduling schema/API/page; those remain P5.
3. **P1 backend, frontend login and authentication integration tests are Done; the P1 exit gate is met.**
   - Backend: Spring Security, `app_user` (`V2__create_app_user.sql`), environment-seeded Administrator (only while the table is empty), bcrypt cost-12 password hashing with SHA-256 pre-hash for the 12–128 character policy, forced first-login change, 5-failure/15-minute lockout returning `ACCOUNT_LOCKED` from the fifth failure, server-side reset script, HttpOnly/SameSite session cookie, same-site/Secure-aware CSRF cookie/header, auth endpoints, deny-by-default ADMIN filter and JSON 401/403 are implemented and tested.
   - Frontend: `/login` P01, session probe/auth state, `RequireAuth` with safe intended-destination redirect, forced `/change-password` screen, CSRF cookie/header handling, authenticated shell with Administrator account menu/Logout, temporary-lock message and 401/403 notices are implemented and browser-verified against an isolated temporary backend/account (never the user's Administrator).
   - Integration tests: `AuthIntegrationTest` enumerates every protected API route to verify anonymous 401 and TEACHER/STUDENT 403 with no data; exercises the seeded Administrator first-login/forced-change/fresh-login/all-collection-access/logout/old-session-401 lifecycle; proves a real state-changing request is rejected without a valid CSRF token and unchanged, then succeeds with one; and retains bootstrap, lockout/reset, session-invalidation, Swagger/health and 29 existing API tests using authenticated fixtures without weakening production security.
   - `GlobalExceptionHandler` returns Spring `ProblemDetail` with an `errors` list for general 400/404/409/500; auth/security errors now have `code`, `fieldErrors` and `traceId`, but the full target envelope and 422/503 mapping remain P1-5.
   - The 29 existing backend tests were adapted with authenticated MockMvc fixtures (without weakening production security), and 21 auth/bootstrap/policy tests now pass (50 total). The full-stack browser login journey was also verified against an isolated throwaway PostgreSQL/backend and temporary Administrator account; temporary services were removed.
   - Swagger/OpenAPI requires an authenticated ADMIN session (disabled by default in production compose); `/actuator/health` is public and detail-free (P1-6 Done).
4. **P2–P4 exist in a target-incompatible shape.** They are useful CRUD foundations but do not meet P2–P4 exit gates:
   - Curriculum has no `academic_year_id` or `required_room_type`; uniqueness is `(level_id, stream_id, subject_id)`; the page compares weekly hours with a fixed 35.
   - Rooms store free-text `room_type`; there is no controlled room-type list.
   - Enrollments have no `academic_year_id`, no composite class/year foreign key and no partial unique active index; service checks are not concurrency-safe and updates can change student or class.
   - Teaching assignments have a hard unique constraint and are updated in place; there is no active/version history and no teacher unavailability API or grid.
   - Weekly-limit handling exists only as a frontend constant `WEEKLY_HOURS_LIMIT = 16` with `>` and a projected-load warning when `weeklyHours + assignedHours > 16` (`AssignTeacherDialog.jsx`, strings; commits `9f5c989`, `1789447`). The target is a configurable global **hard** limit (default 16, 1–35) with per-teacher override, backend H-09 enforcement and per-subject shortage diagnostics (D02, D19); the frontend still has no effective/configurable limit and the backend has no weekly-limit or shortage implementation.
   - Time slots have 35 seeded rows but no `enabled` flag, API or page; `solver_settings`, `timetable_score` and `absence` do not exist.
   - Overview is a placeholder with no backend aggregation.
   - Students API supports class/status filters and active-class output, but the page lacks the target year/status/active-class filters and enrollment-history drawer.
   - Delete restrictions rely on database foreign-key failures mapped to a generic 409 message, not the target's exact reason text or target-specific rules.
5. **Some schema objects exist ahead of their roadmap phase.** `V1__init.sql` already defines `timetables` (including the `no_overlapping_published` exclusion constraint), `time_slots`, `lessons`, `teacher_availability`, `subject_room_requirements`, `terms`, `assessments` and `grades`, with no services, APIs or pages. These are not evidence that P5, P6, P7 or L1 are done. `teacher_availability` uses a boolean `available` shape that the target supersedes with unavailable-slot rows; `subject_room_requirements` is superseded by curriculum `required_room_type`; `terms`/`assessments`/`grades` remain Later.
6. **Operational artefacts are ahead of P8.** `compose.prod.yaml`, `Caddyfile`, the backup/restore scripts and `scripts/reset-admin-password.sh` already exist. The P1 authentication deployment gate is met, but production deployment remains blocked by the remaining V1 release gates (`P8-1`–`P8-8`, including incomplete P2–P7 functionality); the README warns not to start the production stack. Backup/restore scripts exist, but the P8-5 drill evidence does not.
7. **Open questions can change task outputs.** Q-03, Q-04, Q-06 and Q-21 were resolved by P0-3 (Section 17.3 of `docs/design.md`). Q-01, Q-02, Q-05–Q-20 and Q-22–Q-24 and assumptions AS-01–AS-12 remain open. For Q-18, P1-2 records working defaults (12–128 character password policy, 30-minute idle timeout, 5-failure/15-minute lockout, forced change after bootstrap/reset) while maximum session lifetime and concurrent-session policy still need school confirmation. In particular, room types (Q-09), overtime override approval metadata (Q-01), heavy-subject threshold/formula (Q-02, Q-05), curriculum delete rules (Q-07), year-selector empty state (Q-17), school timetable review notes (Q-23, "none yet") and demo seed details (Q-24, deferred pending exact SQL/diff approval) affect P2/P3/P5/P8. The roadmap records these as dependencies; it does not promote any provisional assumption, working default or current-code constant into a school rule. P0-3 approved the four soft weights 10/6/4/3 as provisional/configurable working defaults (not school rules), retained the S-03 rule with threshold 2.5/formula open, and approved the six-category reason analyzer as documented heuristic semantics. Earlier P0-2 placeholders such as the fifth soft weight/S-05, `weeklyWarningWeight`, 30-hour scenarios and the 12/20 scenario limits were superseded and are not part of the locked target.

---

## Updating this file

After each finished task:

1. Change its status in the phase table from `To do` or `Partial` to `Done` (or to `Partial` with the remaining gap stated). Keep evidence: commit hash, migration name, test or check performed.
2. Update the phase's status line and Done/Partial/To do counts, the Summary row and subtotal, and the phase's **Next task** (first unfinished task in dependency order). Update **Global next task** at the top when it changes.
3. Keep the deployment gate true: `P8-8` cannot become Done while any of `P1-2`, `P1-3`, `P1-4`, or `P8-1`–`P8-7` is not Done.
4. If implementation reveals a design change, record it under [Differences from the design](#differences-from-the-design) or update `docs/design.md` separately. Do not silently widen scope here.
5. Add one line to the update log. Do not change application code merely to update this file.

## Update log

| Date | Change | Evidence |
|---|---|---|
| 2026-12-24 | Initial comparison of the design roadmap with the current code; created this tracker. | `main` at `f55e578`; `docs/design.md` Section 15 and Appendix A; direct inspection of backend, frontend, migrations and tests. |
| 2026-12-24 | Completed `P0-1` (scaffold/dataset/model/smoke boot only); P0 now 1 Done / 0 Partial / 2 To do, V1 subtotal 9 / 7 / 38; next task `P0-2`. | Branch `feature/p0-1-solver-prototype`; `mvn -f prototype/solver-p0/pom.xml clean test` 17/17 pass; 2 s CLI smoke run; `prototype/solver-p0/README.md` and `REPORT.md`. No app, schema, DB or compose changes. |
| 2026-12-24 | Completed `P0-2` (experimental rules, independent validation, reasons, weight experiments, 4-class and multi-seed 20-class benchmarks, Spring Boot compatibility finding); P0 now 2 Done / 0 Partial / 1 To do, V1 subtotal 10 / 7 / 37; next task `P0-3`. | Branch `feature/p0-2-solver-rules`; `mvn -f prototype/solver-p0/pom.xml clean test` 51/51 pass; 4-class 120/120 at 5 s, score `0hard/0medium/-342soft`; 20-class seeds 1–3 at 600 s: 600/600 placed, complete at 12.3–23.4 s, scores `-2694..-2711` (30 s), `-2608..-2628` (120 s), `-2320..-2349` (600 s); impossible 17/20 with 3 `DAILY_LIMIT` reasons; temp Spring Boot 4.2.0 / Java 21 project compiled with Timefold starter 2.9.0. Evidence in `prototype/solver-p0/README.md` and `REPORT.md`. No backend, frontend, schema, DB or compose changes; not pushed. (Superseded by the Sport 2h/H-09/28-period runs: see P0-2 row and 2026-12-25 log.) |
| 2026-12-25 | Completed `P0-3` decision lock (P0 exit gate accepted); P0 now 3 Done / 0 Partial / 0 To do, V1 subtotal 11 / 7 / 36; global next task `P1-2`. | Branch `feature/p0-3-decision-lock`: `docs/design.md` v1.1 (Section 1.6 D15–D21, Section 17.3 resolved Q-03/Q-04/Q-06/Q-21, open Q-23/Q-24), `prototype/solver-p0/REPORT.md` Section 10, `prototype/solver-p0/README.md`, `docs/ROADMAP.md`, regenerated `docs/design.pdf`; `final_check.py` and `check_roadmap.py` clean. Approved P0-3 package, solve time 1–600 s default 120 s with background/Stop keeping best result, S-03 retained with threshold 2.5/formula open, review notes "none yet", demo seed rebalancing deferred (7 teachers, 11 unstaffed offerings, 67 excess periods; approved per-teacher overrides are an alternative) with exact SQL/diff approval required. Related frontend projected-load warning already committed separately (`1789447`, following `9f5c989`); no P0-3 application, prototype, schema, DB, migration or compose changes; not pushed. |
| 2026-12-25 | Completed `P1-2` authentication backend and `P1-6` health endpoint; P1 now 3 Done / 2 Partial / 2 To do, V1 subtotal 13 / 7 / 34; global next task `P1-3`. | Branch `feature/p1-2-auth-backend`: pre-migration backup `backups/school_20261225_123252.dump`; `V2__create_app_user.sql`; Spring Security auth API, session/CSRF, forced password change, lockout and reset script; `mvnw test` 46/46 pass; local DB migrated forward to V2; isolated throwaway-PostgreSQL jar smoke test passed health, anonymous 401, Swagger restriction, cookie/CSRF flags, login/wrong-password/CSRF/logout, forced change, Secure cookies, restart without bootstrap env and non-web reset mode; reset script syntax-checked with Git Bash. Local Compose backend restart awaits a stronger local `.env` bootstrap password (no value logged); no frontend login, merge, push or production deployment yet. |
| 2026-12-25 | Completed `P1-3` frontend login; P1 now 4 Done / 2 Partial / 1 To do, V1 subtotal 14 / 7 / 33; global next task `P1-4`. | Branch `feature/p1-2-auth-backend`: `/login` P01, `AuthProvider` session probe/state, `RequireAuth` with safe intended-destination redirect, `/change-password` forced change and success notice, CSRF-aware API client with 401/403 handling, authenticated `AppShell` account menu/Logout and global notices, clear temporary-lock UI message fed by backend `ACCOUNT_LOCKED`; `mvnw test` 46/46 pass; frontend `npm run lint` and `npm run build` pass; browser-verified with an isolated throwaway PostgreSQL/backend and temporary test account (anonymous redirect and deep-link preservation, required-field validation, invalid credentials, 5th/6th failure lockout message and correct password while locked, forced change, logout, reload persistence, session-expiry 401 and `PASSWORD_CHANGE_REQUIRED` 403). Temporary services removed; local Compose backend still awaits a compliant `.env` bootstrap password (not printed); no merge, push or production deployment. |
| 2026-12-25 | Completed `P1-4` authentication integration tests and P1 exit gate; P1 now 5 Done / 2 Partial / 0 To do, V1 subtotal 15 / 7 / 32; global next task `P2-6`. | Branch `feature/p1-2-auth-backend`: `AuthIntegrationTest` extended with dynamic protection checks across every protected API endpoint (anonymous `401 UNAUTHENTICATED`, TEACHER/STUDENT `403 FORBIDDEN` with no data), seeded Administrator full first-login/forced-change/fresh-login/all-collection-access/logout/old-session-401 lifecycle, and real state-changing CSRF rejection-without-mutation then valid-token success; existing auth/bootstrap/lockout/reset/session tests and 29 authenticated API tests retained. `mvnw test` 50/50 pass; frontend `npm run lint` and `npm run build` pass; full-stack browser journey verified against an isolated throwaway PostgreSQL/backend and temporary Administrator account (anonymous deep-link destination preservation, forced password change, success notice, re-login to intended page, authenticated shell/API, reload persistence, logout, old-session 401, protected-route redirect). Temporary services removed; local Compose user database/Administrator untouched; no merge, push or production deployment. |
