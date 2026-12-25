# Functional System Design Document

**Lycée Management and Timetable System**

Algerian lycée · V1 baseline with Later-phase outlook

| Field | Value |
|---|---|
| Document ID | FSD-LYCEE-V1 |
| Version | 1.1 |
| Date | 25 December 2026 |
| Status | Development reference |
| Audience | Development team, QA, product owner |
| Classification | Internal project documentation |

**How to read this document.** This is the target-system design, not a description of the current code. **V1** marks the first release; **Later** marks capabilities deliberately deferred. The word *must* is normative. Code-specific observations appear only in Appendix A.

## Contents

<!-- TOC:START -->
_Contents are generated from the numbered headings._
<!-- TOC:END -->

## 1. Project overview

### 1.1 Purpose

This document is the main functional reference for building and testing a management system for one Algerian lycée. The system has two product goals:

1. **Timetabling:** generate the best possible weekly timetable from the school's own academic, staffing and room data.
2. **School dashboard:** maintain a trustworthy operational record of students, teachers, classes, rooms, grades (Later) and absences (V1, last phase).

Users in V1 are limited to one **Administrator** role. Teachers and students receive access **Later**. The defined stack is React, Spring Boot, PostgreSQL, Flyway, Timefold Solver and Docker Compose.

### 1.2 Product goals and success measures

| Goal | What it means | V1 success measure |
|---|---|---|
| G1 — Best possible timetable | Every required weekly hour is placed within the hard rules; soft rules are optimised transparently; incomplete results are visible, not hidden. | A full timetable for the academic year is generated from system data, passes all hard rules, saves its score, and can be published. Partial results list every unplaced lesson and a reason. |
| G2 — Reliable school record | Students, teachers, classes, rooms, curriculum and staffing are managed in one place and scoped by academic year. | Class rosters, staffing coverage and teacher loads are derived correctly from stored data; no conflicting active enrollment can exist. |
| G3 — Safe change over time | Published and archived timetables remain readable while the school continues to operate. | Editing a published timetable happens in a new draft; publishing the replacement ends and archives the earlier version without overlapping published dates. |

### 1.3 Scope by release

| Capability | V1 | Later |
|---|---|---|
| Identity | Single Administrator account seeded from environment configuration; login, session, logout. | Teacher and student access. |
| Academic setup | Academic years, levels, streams, subjects, rooms, weekly time slots, enabled/disabled slots. | Additional reference-data extensions as needed. |
| Curriculum | Curriculum entry per academic year, level, stream and subject with coefficient and weekly hours; lab hours are part of weekly hours; Sport is 2 periods per class per week and class totals are never padded. | — |
| Staffing | Teachers (one subject each), optional hard daily hour limit, optional per-teacher weekly overtime override, unavailability, teaching assignments, derived class staffing, teacher load and subject-shortage reporting. | — |
| Students and enrollment | Students, class enrollment, four enrollment statuses, DB-enforced single active enrollment per student per year, derived active class. | — |
| Timetabling | Full timetable draft generation with Timefold, hard/soft rules, saved scores, partial drafts with reasons, manual edits, locking, publishing, replacement and archiving. | Half groups; 4-hour lab blocks. |
| Overview | Simple, year-scoped operational overview, readiness alerts, staffing/limit alerts, timetable status and score summary. | Richer analytics/reporting as agreed. |
| Grades | Not in V1. | Terms, assessments and grades. |
| Absences | Basic absence record per student per lesson, as the last V1 phase. | Attendance analytics/rules if agreed. |
| Access model | One Administrator. | Teacher and student users with scoped permissions. |

### 1.4 School profile and time model

| Item | Confirmed description |
|---|---|
| Classes | About 7–8 classes of 1AS, 6–7 of 2AS and 5 of 3AS; up to 40 students per class. |
| Streams | 1AS: Sciences et Technologie, Lettres. 2AS/3AS: Sciences expérimentales, Mathématiques, Gestion et économie, Lettres et philosophie, Langues étrangères, and four technical-math options. |
| Teaching week | Sunday to Thursday. |
| Daily periods | 7 periods: 08:00–09:00, 09:00–09:55, 10:05–11:00, 11:00–12:00, 13:00–14:00, 14:00–15:00, 15:00–16:00. Break: 09:55–10:05. |
| Weekly hour | One weekly hour equals one period. |
| Time-slot control | Time slots can be switched off; disabled slots are not used by timetabling. |

The official stream list, curriculum hours and coefficients are school data. They are not fixed by this document and remain subject to Section 17.

### 1.5 Canonical names

The same names are used in pages, workflows, rules, tables and diagrams.

| Term | Meaning | Phase |
|---|---|---|
| Academic year | A school year with a unique label and start/end dates; all classes and curriculum are scoped to it. | V1 |
| Level | A year group such as 1AS, 2AS or 3AS with a unique order number. | V1 |
| Stream | A study stream such as Sciences et Technologie or Mathématiques. | V1 |
| Subject | A teachable discipline with a unique code and name. | V1 |
| Curriculum entry | One subject offering for an academic year + level + stream, with coefficient, weekly hours and optional required room type. | V1 |
| Class | A taught group in one academic year, with a level, stream, optional home room and optional capacity. | V1 |
| Home room | The class's default room for lessons that do not require a special room type. | V1 |
| Room | A physical room with type and informational capacity. | V1 |
| Time slot | One enabled or disabled period on a day of the Sunday–Thursday week. | V1 |
| Student | A person who can be enrolled in classes across academic years. | V1 |
| Enrollment | The link between a student, a class and an academic year, carrying a status. | V1 |
| Active class | The class of a student's ACTIVE enrollment in a given academic year; otherwise none. | V1 |
| Teacher | A staff member with exactly one subject specialty, optional daily hour limit, optional approved weekly overtime override and unavailability slots. | V1 |
| Teaching assignment | The active link between one teacher, one class and one subject. | V1 |
| Lesson occurrence | One required period of a class-subject pair in a timetable; all weekly hours of a curriculum entry produce lesson occurrences. | V1 |
| Timetable | A year-scoped weekly plan with validity dates and a lifecycle status, containing all lesson occurrences for the year's classes. | V1 |
| Draft / Published / Archived | The three timetable lifecycle states. | V1 |
| Locked lesson | A placed lesson in a draft that the solver and manual move operation must not move until unlocked. | V1 |
| Unplaced lesson | A lesson occurrence in a draft with no time slot/room and a reason. | V1 |
| Score | The saved soft-rule evaluation and settings snapshot for a timetable. | V1 |
| Absence | A record that a student was absent from a specific lesson occurrence on a specific date. | V1 (last phase) |
| Grade | An assessment result for an enrollment. | Later |

### 1.6 Confirmed design decisions

| ID | Decision |
|---|---|
| D01 | V1 has one Administrator account, created from environment configuration at initial startup. There is no self-registration. |
| D02 | The weekly teaching-hour limit is a **global, configurable hard rule**, default **16 periods per week**. Each teacher may have an optional per-teacher `max_hours_per_week` override for approved overtime (1–35; blank uses the global limit). A timetable must never place a teacher above the effective limit (H-09); exceeding it is never a soft warning. When teacher capacity is insufficient, readiness reports each short subject and the number of periods that cannot be placed. |
| D03 | The daily hour limit is **per teacher** and **hard** when set. Blank means no daily limit. |
| D04 | A subject is **heavy** for a curriculum entry when that entry's coefficient is strictly greater than a configurable positive threshold. The current S-03 rule is retained; threshold **2.5** and the exact earliness formula are recorded as provisional and remain open for school confirmation (Q-02, Q-05). |
| D05 | Every class needs a home room before solving. A lesson uses the home room unless its curriculum entry requires a special room type, in which case a matching room is used. |
| D06 | A class capacity of blank/null means unlimited. Room capacity is informational and is never checked by the solver in V1. |
| D07 | A student may have at most one ACTIVE enrollment per academic year; this is enforced by the database. Enrollment statuses are ACTIVE, PASSED, REPEATED and LEFT. |
| D08 | A basic absence is recorded **per student per lesson**: date, enrollment, linked lesson occurrence, JUSTIFIED/UNJUSTIFIED status and optional note. |
| D09 | Timetable generation defaults to **120 seconds**, configurable from **1 to 600 seconds**. Long runs execute in the background, remain visible across navigation, and can be stopped by the Administrator, keeping the best result found so far. |
| D10 | A new timetable's valid-from/valid-to dates are prefilled from the academic year and editable. Blank valid-to means until the end of the academic year. |
| D11 | Timetables are Draft, Published or Archived. Editing a published timetable creates a new draft; publishing the replacement ends and archives the old one. A locked lesson must be unlocked before it can be moved. |
| D12 | V1 is in English, with externalised text, locale-aware formatting and layout prepared for French and Arabic (RTL) later. |
| D13 | Lab hours are included in `weekly_hours`; V1 has no separate lab-hour quantity and no 4-hour lab blocks. |
| D14 | Sport is **2 periods per class per week**. A class's weekly total is the sum of its curriculum entries (for example 28 periods in the fictional P0-2 heavy-load scenarios, with Sport 2h); other subjects are never padded to keep a 30-period total. |
| D15 | Each lesson occurrence has one atomic planning variable, **`Placement(time_slot, room)`** (both values set together or both null). Locks are solver pins (`@PlanningPin`); invalid locked placements are blocked by readiness check TS-08 before solving in P5. |
| D16 | The solver score has three levels: hard violations, then **medium completeness** (`-1` per unplaced or partially placed lesson), then weighted soft penalties. H-10 remains the separate publish completeness gate. |
| D17 | Soft rules: **S-01** class gaps and **S-02** teacher gaps count empty periods strictly between the first and last placed lesson per class/teacher per day (lunch break is not modelled); **S-03** heavy subjects early keeps the current prototype `(periodNo - 1)` penalty per placed heavy lesson, with threshold 2.5 and exact formula open for school confirmation; **S-04** subject spread counts `occurrenceCount - 1` per class/subject/day with repeated occurrences. The four positive weights remain provisional and configurable; working defaults **10/6/4/3** are not school rules. |
| D18 | Unplaced lessons use six stable reason categories with context and deterministic sorting: TEACHER_UNAVAILABLE, DAILY_LIMIT, CLASS_SLOT_SHORTAGE, ROOM_TYPE_UNAVAILABLE, LOCKED_CONFLICT and NO_COMMON_SLOT. The analyzer's counterfactual order is a documented heuristic, not a proof of infeasibility. |
| D19 | Staffing capacity/shortage reporting runs before solving (TS-06, BR-E11), and the assign-teacher dialog warns when projected load would exceed the effective hard limit. Demo seed rebalancing is approved only as a later task: add 7 same-subject teachers (AR, EN, EPS, FR, INFO, MATH, PHY), staff 11 unstaffed offerings and redistribute 67 excess periods so all teachers are at or below 16; approved per-teacher overrides are an alternative. No database or seed change is made now; the exact proposed SQL/diff must be shown and approved first. |
| D20 | Timetable review notes: **"none yet"**; school review remains open (Q-23). |
| D21 | P0-2 Timefold handoff accepted: Timefold Solver 2.9.0 against the backend's Spring Boot 4.2.0 / Java 21 baseline; the Spring Boot starter/Jackson BOM alignment gets a backend smoke test when the dependency is added in P5. |

## 2. System actors

### 2.1 Actors

| Actor | Type | Phase | Goals and responsibilities | Access boundary |
|---|---|---|---|---|
| Anonymous visitor | Human | V1 | Reach the application and sign in. | Login page and login request only. |
| Administrator | Human | V1 | Prepare data, manage enrollments and staffing, generate and publish timetables, record absences, monitor readiness. | All V1 pages and operations through the authenticated API. Single account. |
| Teacher | Human | Later | Access scoped teacher functions to be specified in a later phase. | No application access in V1; role reserved. |
| Student | Human | Later | Access scoped student functions to be specified in a later phase. | No application access in V1; role reserved. |
| Timefold Solver | System | V1 | Build the best timetable it can within the hard rules and time budget, under an Administrator's generation request. | Invoked only inside the backend; no direct external interface. |
| School database | System | V1 | Persist data and enforce database constraints. | Reached only through the backend; no user access. |

A deployment operator provisions the host, secrets and environment-seeded Administrator credentials. This is a technical deployment responsibility, not an application role.

### 2.2 Actor rules

- All human interaction goes through the React SPA and the backend API; the solver and database are never called directly by a browser.
- The solver only executes work requested by the backend on behalf of the Administrator.
- Teacher and student roles must not be partially exposed in V1; the permission model is designed so they can be added without changing ownership of existing data.

## 3. General architecture

### 3.1 Architectural style

The target is a **modular monolith** deployed as two application containers plus PostgreSQL:

- A **React single-page application (SPA)** provides all pages and client-side form validation.
- A **Spring Boot backend** owns authentication, business rules, transactions and a REST API under `/api/v1`.
- **Timefold Solver** runs in-process in the backend, behind a solver adapter, so the timetable domain and transactional persistence remain in one deployable unit.
- **PostgreSQL** is the single source of truth. **Flyway** applies forward-only schema migrations at backend startup.
- **Docker Compose** describes the local stack and the production topology, with environment-based configuration.

### 3.2 Architecture diagrams

```mermaid
flowchart LR
  Admin["Administrator<br/>web browser"] --> FE["Frontend container · Nginx<br/>React SPA · /api reverse proxy"]
  FE --> BE["Backend container · Spring Boot<br/>REST API · session auth · domain services<br/>Timefold adapter · JPA transactions"]
  BE --> DB[("PostgreSQL<br/>source of truth")]
  Flyway["Flyway migrations"] -.-> DB
```

**Figure 3.1 — Deployment view of the target architecture.** All access is mediated by the backend; the solver runs in-process inside the backend container and PostgreSQL is the only persistent store.

```mermaid
flowchart TB
  API["REST API /api/v1<br/>session auth · ADMIN guard · CSRF"] --> MOD["Domain services<br/>academic setup · curriculum and staffing<br/>people and enrollment · scheduling<br/>absences · overview"]
  MOD --> SOL["Solver adapter<br/>in-process Timefold Solver · 1–600 s budget · Stop"]
  MOD --> JPA["Repositories · JPA · transactions"]
  JPA --> DB[("PostgreSQL")]
  Flyway["Flyway forward migrations"] --> DB
```

**Figure 3.2 — Backend component view.** The REST API delegates to domain services, which enforce business rules inside transactions. Only the scheduling module calls the solver adapter; Flyway applies forward-only migrations at startup.

### 3.3 Backend module responsibilities

| Module | Responsibilities |
|---|---|
| Identity and access | Administrator bootstrap from environment, password hashing, login/logout, session and CSRF protection, role guard, 401/403 responses. |
| Academic setup | Academic years, levels, streams, subjects, rooms, time slots and solver settings; referential checks. |
| Curriculum and staffing | Curriculum entries per year/level/stream, required room type, teachers, weekly overtime overrides, unavailability, teaching assignments, derived staffing coverage, teacher loads and per-subject shortage diagnostics under the hard weekly limit. |
| People and enrollment | Students, enrollment lifecycle, capacity checks, single-active-enrollment invariant, active class and class roster views. |
| Scheduling | Timetable lifecycle, validity dates, lesson occurrences, readiness checks, manual edits, locking, scoring, publishing, replacement and archiving. |
| Solver adapter | Converts a draft's inputs into a Timefold problem, runs with a hard time budget, returns placements, unplaced lessons with reasons, soft-rule measures and H-09/staffing diagnostics. |
| Absences | Per-lesson absence records and validation against eligible timetables, lessons, dates and enrollments. |
| Overview | Read-only, year-scoped aggregates: counts, staffing coverage, timetable status, readiness alerts and staffing/limit shortage alerts. |
| Shared kernel | Input validation, error envelope, pagination, date handling, i18n message keys, auditing timestamps and transaction helpers. |

### 3.4 Frontend module responsibilities

| Module | Responsibilities |
|---|---|
| App shell and navigation | Authenticated layout, main navigation, setup navigation, academic-year selector, user menu/logout, responsive behaviour. |
| Feature pages | Overview, Students, Teachers, Classes and Class detail, Timetables and Timetable workspace, Absences, setup pages, Login. |
| API client and query cache | Typed wrappers around `/api/v1`, credentials for session cookie, CSRF header for state changes, cache invalidation after mutations. |
| Auth guard | Redirects unauthenticated users to Login and preserves the intended destination. |
| Forms and validation | Field limits mirror the backend, inline field errors, disabled submit while pending, confirmation dialogs for destructive actions. |
| Presentation | Shared tables, status badges, dialogs, toasts, empty/loading/error states, externalised strings and RTL-ready layout primitives. |

### 3.5 Runtime and deployment view

| Aspect | Design |
|---|---|
| Containers | `frontend` (Nginx serving the React build and proxying `/api`), `backend` (Spring Boot), `db` (PostgreSQL). |
| Persistence | One PostgreSQL data volume owned by `db`; backups are taken before risky operations and on a schedule. |
| Startup | Backend waits for database health, runs Flyway migrations, validates the JPA mapping and starts. On first start with no Administrator account, it creates the account from environment configuration. |
| Local access | Browser reaches the frontend on localhost; the API is reached through the same origin; published container ports bind to loopback only. |
| Production access | Traffic enters through TLS termination/reverse proxy; only the proxy is publicly reachable; database and backend remain on the internal network. Production deployment is not approved until authentication exists and is verified. |
| Configuration | Database credentials, Administrator bootstrap credentials and session secrets come from environment configuration, never from the repository. |
| Migrations | Applied `V1` migrations are never edited. Schema changes, including constraints required by this design, are delivered as new forward migrations. |

### 3.6 Cross-cutting design rules

| Concern | Rule |
|---|---|
| Validation | The backend is authoritative; the frontend mirrors limits for immediate feedback. Invalid requests never change state. |
| Transactions | Every command is atomic. A failure returns an error and leaves prior state intact. |
| Auth | Every API endpoint except login (and the session probe) requires an authenticated Administrator session. UI hiding is never the only protection. |
| API data format | JSON with ISO-8601 dates and times, numeric IDs, explicit nulls for optional values. |
| Error contract | Stable error envelope described in Section 14.2. |
| Internationalisation | User-facing strings are not hard-coded in components; layout uses logical directions so French and Arabic can be added later. |
| Observability | Structured logs and a trace ID in error responses; no passwords, session tokens or unnecessary personal data in logs. |

## 4. Permissions matrix

### 4.1 Roles and V1 boundary

| Role | V1 status | Description |
|---|---|---|
| Anonymous | Active | Not signed in. Can only view Login and submit login credentials. |
| Administrator | Active | The single school administrator account. Full access to every V1 page and action. |
| Teacher | Later | No account or permission in V1. Future access scope must be defined before implementation. |
| Student | Later | No account or permission in V1. Future access scope must be defined before implementation. |

### 4.2 Page and capability matrix

| Page or capability | Anonymous | Administrator (V1) | Teacher (Later) | Student (Later) |
|---|---|---|---|---|
| Login / logout | Login only | Logout; Login redirects to Overview | TBD | TBD |
| Overview | — | Full | TBD | TBD |
| Students | — | Full | — in V1 | — in V1 |
| Teachers and unavailability | — | Full | — in V1 | — in V1 |
| Classes and Class detail | — | Full | — in V1 | — in V1 |
| Enrollment: enroll, change status, remove | — | Full | — in V1 | — in V1 |
| Setup: academic years, levels, streams, subjects, rooms | — | Full | — in V1 | — in V1 |
| Setup: curriculum, time slots, solver settings | — | Full | — in V1 | — in V1 |
| Timetables: view, create, generate, edit, lock | — | Full | TBD | TBD |
| Timetables: publish, replace, archive | — | Full | TBD | TBD |
| Absences | — | Full | TBD | TBD |
| Grades | — | — in V1 | TBD | TBD |

### 4.3 Authorization rules

1. **Deny by default:** only the login endpoint (and session probe) is public; every other API route requires an authenticated session and the ADMIN role.
2. **Backend enforcement:** the UI may hide links or disable buttons, but the backend rejects unauthorized requests with 401 (not authenticated) or 403 (authenticated but not allowed).
3. **Bootstrap:** the Administrator account is created from environment configuration when no Administrator exists. No registration page exists.
4. **Session hygiene:** session cookie is HttpOnly and SameSite; state-changing requests require a valid CSRF token; logout invalidates the session. Repeated failed logins are slowed by a 15-minute lockout after 5 failures, initial/reset passwords force a change at first login, and password reset is a documented server-side procedure.
5. **Future roles:** teacher/student roles will reuse the same authentication and authorization boundary, with object-scoped access defined in a later design. They must never gain access to Administrator operations by default.
6. **Operational endpoints:** Swagger/OpenAPI and Actuator endpoints require an authenticated ADMIN session and are disabled in production where configured; only the health check (`/actuator/health`) is public on the backend and exposes no details.

## 5. Application pages

### 5.1 Navigation and shared behaviour

| Area | Contents |
|---|---|
| Top bar | Product name, current academic-year selector (defaults to the latest academic year by start date), administrator menu with Logout. |
| Main navigation | Overview, Students, Teachers, Classes, Timetables, Absences. |
| Setup navigation | Subjects, Curriculum, Rooms, Time slots, Academic years, Levels, Streams, Solver settings. |
| Shared list behaviour | Search, relevant filters, pagination, loading skeleton, empty state, inline error with Retry, sortable or deterministic ordering. |
| Shared form behaviour | Labels, required markers, limits mirrored from the backend, inline field errors, form-level error, Cancel/Save, pending state, unsaved-change protection where practical. |
| Shared safety behaviour | Destructive actions require confirmation; Published and Archived timetables are read-only; deleted or blocked records show the exact reason. |
| Responsive behaviour | Desktop-first for school administration; tables scroll or collapse safely on narrow screens without hiding required actions. |

All pages are in **English in V1**. Text is loaded from message resources so French and Arabic translations can be added later; layout primitives avoid hard-coded left/right assumptions.

### 5.2 Core pages

#### P01 · Login — `/login` — V1

| Item | Detail |
|---|---|
| Purpose | Authenticate the single Administrator and open an authorised session. |
| Key elements | Product identity, Username, Password, Sign in button, inline error area. |
| Functions | Validate non-empty fields; submit credentials; on success go to Overview or the originally requested page; on failure show a generic message; redirect an already authenticated user to Overview. |
| Access | Anonymous visitor and Administrator. The only page reachable without a session. |

#### P02 · Overview — `/` — V1

| Item | Detail |
|---|---|
| Purpose | Give a simple, year-scoped operational snapshot and expose readiness problems before timetabling. |
| Key elements | Academic-year selector; KPI tiles for active students, teachers, classes and staffing coverage (staffed curriculum subjects / required subjects); timetable status card for the year (current published timetable, open drafts, validity, full/partial state, unplaced count, score summary); staffing card (subjects short of teacher capacity under the hard weekly limit, with shortage periods); readiness alerts (classes without home room, curriculum entries without teacher, missing curriculum, stale drafts, teachers assigned above their effective weekly limit); quick links to affected pages. |
| Functions | Change academic year; open a class, student filter, curriculum, staffing item, draft or published timetable; refresh data after mutations elsewhere. |
| Access | Administrator · V1. |

#### P03 · Students — `/students` — V1

| Item | Detail |
|---|---|
| Purpose | Maintain student records and see each student's current and historical enrollment position. |
| Key elements | Search by name; filters for academic year, active class and enrollment status; table with name, birth date, active class (or “No active class”), status and actions; Add/Edit student dialog; student detail drawer with enrollment history (year, class, status) and links to absence history. |
| Functions | Create, edit and delete a student when no enrollment blocks deletion; filter and search; open the class of an active enrollment; open the student's year history. Enrollment creation, status change and removal are performed from Class detail (P06) so capacity and class context are explicit. |
| Access | Administrator · V1. |

#### P04 · Teachers — `/teachers` — V1

| Item | Detail |
|---|---|
| Purpose | Maintain teachers, their specialty, daily limit, weekly overtime override, unavailability and teaching load. |
| Key elements | Search; filter by subject; year selector for load statistics; table with name, email, subject, daily hour limit (or “No limit”), weekly overtime override (or “Global limit”), effective weekly limit, derived weekly hours against that limit, classes taught; Add/Edit teacher dialog; teacher detail drawer with current-year teaching assignments and a Sunday–Thursday × 7-period unavailability grid. |
| Functions | Create, edit and delete a teacher when no assignment exists; set or clear the daily limit (1–7, blank = no limit); set or clear the approved per-teacher weekly overtime override (1–35, blank = global hard limit, default 16); mark/unmark unavailable time slots; view derived weekly hours, effective weekly limit and classes count for the selected academic year; show an H-09 overload marker when derived weekly hours exceed the effective limit; open the affected class. Subject change is refused while the teacher has an assignment for the current subject. |
| Access | Administrator · V1. |

#### P05 · Classes — `/classes` — V1

| Item | Detail |
|---|---|
| Purpose | Maintain classes for the selected academic year and reach class rosters and staffing. |
| Key elements | Filters for academic year, level and stream; search; table with class name, academic year, level, stream, home room, active students / capacity (“Unlimited” when blank), staffing coverage and actions; Create/Edit class dialog. |
| Functions | Create and edit a class (name, academic year, level, stream, optional home room, optional capacity); delete only when no enrollments, teaching assignments, lessons or absences depend on it; open Class detail; surface a “home room required for solving” warning without blocking class creation. |
| Access | Administrator · V1. |

#### P06 · Class detail — `/classes/:id` — V1

| Item | Detail |
|---|---|
| Purpose | Operate one class: overview, active roster, enrollment changes and staffing. |
| Key elements | Header with class name, year, level, stream and back link; Enroll student action; capacity indicator (blank capacity shows “Unlimited”); tabs Overview, Students and Staffing. **Overview:** home room, capacity, active-student count, staffing summary, missing-subject count and subject-shortage alert when teacher capacity is below required periods under the hard weekly limit. **Students:** active roster with student name, birth date and Status change / Remove actions. **Staffing:** one row per curriculum entry with subject, coefficient, weekly hours, required room type, assigned teacher or “No teacher”, and Assign/Change teacher / Remove teacher actions. |
| Functions | Open Enroll student dialog (P06a); change enrollment status (ACTIVE, PASSED, REPEATED, LEFT); remove an enrollment; assign, change or remove a teacher for a curriculum subject. Mutations refresh the roster, staffing, coverage, teacher loads, student active class and Overview data. |
| Access | Administrator · V1. |

| Dialog | Elements and behaviour |
|---|---|
| P06a · Enroll student | Search students by name; each result shows the student's active class in the selected year or “No active class”. Enroll is disabled when the student already has an active enrollment in the year or the class has a finite capacity that is full. When capacity is blank, the class is never treated as full. On submit, creates an ACTIVE enrollment and shows the new row with its enrollment identifier internally; errors such as a race or capacity change are shown inline and the list refreshes. |
| P06b · Status change | Select one of ACTIVE, PASSED, REPEATED, LEFT; save. Making a student ACTIVE again re-checks class capacity and the single-active-enrollment rule. |
| P06c · Remove enrollment | Confirm deletion. If absences reference the enrollment, deletion is blocked and the message suggests a status change instead. |
| P06d · Assign/Change teacher | Lists teachers specialised in the selected subject with their derived weekly hours, effective hard weekly limit (global limit or approved per-teacher override), remaining capacity and classes count in the selected year, plus the effect of adding this class's weekly hours. Blank daily limit is shown as “No limit”. A candidate whose projected load would exceed the effective weekly limit is flagged as an H-09 overload; the dialog states which subject would be short and by how many periods, and the Administrator can set an approved weekly override on the teacher first. Saves a teaching assignment or replaces the teacher through a new assignment version. |

#### P07 · Timetables — `/timetables` — V1

| Item | Detail |
|---|---|
| Purpose | Create year-scoped timetable drafts and monitor their lifecycle. |
| Key elements | Filters for academic year and status; table with name, academic year, validity range (blank valid-to shown as “Until end of year”), status badge, completeness summary (full / number of unplaced lessons), saved score summary, updated timestamp and Open action; New timetable action and dialog. |
| Functions | Create a draft: name, academic year, valid-from and valid-to prefilled from the selected academic year and editable; blank valid-to means year end. Open a timetable workspace. Published and Archived rows are clearly read-only and expose “Open” and, for Published, “Edit as new draft” from the workspace. |
| Access | Administrator · V1. |

#### P08 · Timetable workspace — `/timetables/:id` — V1

| Item | Detail |
|---|---|
| Purpose | Generate, inspect, adjust and publish one timetable, or inspect its published/archived history. |
| Key elements | Header with name, academic year, status badge and validity dates. **Draft:** Generate button; editable name/validity dates; view switcher By class / By teacher / By room; weekly grid Sunday–Thursday × 7 periods; lesson cards showing subject, class, teacher, room and lock icon; Unplaced lessons panel with reason; Score panel; Staffing check panel (subjects short under the H-09 hard weekly limit) and Teacher weekly load panel; Publish and Delete draft actions; while running, elapsed time, running state and a Stop action. **Published / Archived:** read-only grid, validity banner, score, unplaced count (must be zero for Published), and for Published the “Edit as new draft” action. |
| Functions | Save draft details; run generation in the background using the configured budget (1–600 s, default 120 s) with visible running state, edit lock and Stop action that keeps the best result so far; move or place an unlocked lesson in a compatible slot/room; lock/unlock a placed lesson; re-run generation; refresh a stale draft; publish a complete valid draft, confirming replacement when required; delete a draft; derive a new draft from a published timetable. |
| Access | Administrator · V1. |

Workspace rules: a lesson can only be moved after unlocking; a move that breaks a hard rule is rejected without changing the grid; a partial draft shows “Publish” disabled with the blocking reasons; a running solve disables edits and generation controls for that draft while keeping the run visible across navigation and offering Stop. Stopping ends the run early and applies the best result found so far as a full or partial draft with score and reasons. Manual edits and re-scoring update the workspace immediately.

#### P09 · Absences — `/absences` — V1 (last phase)

| Item | Detail |
|---|---|
| Purpose | Record basic per-student, per-lesson absences from the timetable that is actually in force. |
| Key elements | Context selectors: date, class, lesson occurrence (subject/period/teacher from a Published or Archived timetable whose validity covers the date); list/grid of active students in the class; existing absences for the selected lesson and date; Record/Edit absence dialog with student, JUSTIFIED/UNJUSTIFIED status, optional note and Save; Delete action. |
| Functions | Load students and existing absences for the chosen lesson and date; create or edit an absence; delete an absence; reject selections not covered by a placed lesson in a Published/Archived timetable, a date outside validity, or a date whose weekday does not match the lesson's time slot; prevent duplicate student/lesson/date records. No record means “not marked absent”. |
| Access | Administrator · V1, delivered as the final V1 phase. |

### 5.3 Setup and configuration pages

#### P10–P14 · Simple setup pages

All pages in this table are **Administrator, V1**. Each lists records, supports search where useful, and allows Create/Edit/Delete through a dialog with backend-mirrored validation. Delete is blocked with an explanation when the record is referenced.

| Page | Route | Purpose | Key elements | Functions |
|---|---|---|---|---|
| P10 · Academic years | `/setup/academic-years` | Define school years. | Table: label, start date, end date. Fields: label (max 20, unique), start date, end date. | Create/edit/delete; end date must be after start date; year selector and year-scoped pages refresh after changes. |
| P11 · Levels | `/setup/levels` | Define year groups. | Table: name, order number. Fields: name (max 20, unique), order number (integer ≥ 1, unique). | Create/edit/delete; order controls display order. |
| P12 · Streams | `/setup/streams` | Define study streams. | Table: code, name. Fields: code (max 20, unique), name (max 100). | Create/edit/delete; official list requires school confirmation. |
| P13 · Subjects | `/setup/subjects` | Define teachable subjects. | Table: code, name. Fields: code (max 20, unique), name (max 100). | Create/edit/delete; delete blocked if referenced by curriculum, teachers or assignments. |
| P14 · Rooms | `/setup/rooms` | Define rooms usable in timetables. | Table: name, capacity, room type. Fields: name (max 50, unique), capacity (integer ≥ 1), room type (max 30, from the controlled room-type list). | Create/edit/delete; capacity is informational and never checked by solving or enrollment. |

#### P15 · Curriculum — `/setup/curriculum` — V1

| Item | Detail |
|---|---|
| Purpose | Define, per academic year, level and stream, the subjects taught with coefficient, weekly hours and any required room type. |
| Key elements | Required/selected academic year; filters for academic year, level and stream; weekly-hours summary comparing total curriculum hours with enabled time slots; table with subject, coefficient, weekly hours, required room type and actions; Add/Edit curriculum entry dialog. |
| Functions | Create/edit/delete curriculum entries; unique per year + level + stream + subject; coefficient positive (numeric with one decimal); weekly hours positive integer; optional required room type. Total weekly hours above the enabled-slot count is shown as a readiness warning. Deletion is blocked when a teaching assignment for a matching class and subject depends on it. |
| Access | Administrator · V1. |

#### P16 · Time slots — `/setup/time-slots` — V1

| Item | Detail |
|---|---|
| Purpose | Show the weekly period grid and switch individual time slots on or off. |
| Key elements | Sunday–Thursday rows × 7 period columns with start/end times; enabled toggle per slot; disabled slots visibly muted; summary counts. |
| Functions | Enable or disable a slot. A slot cannot be disabled while any Draft or Published timetable has a placed lesson in that slot; Archived history is unaffected. Disabled slots are excluded from solving and manual placement. |
| Access | Administrator · V1. |

#### P17 · Solver settings — `/setup/solver-settings` — V1

| Item | Detail |
|---|---|
| Purpose | Configure the global inputs for solving and scoring. |
| Key elements | Provisional configurable weights for class gaps, teacher gaps, heavy-subject earliness and subject spread (working defaults 10/6/4/3); weekly teaching limit (global hard limit, default 16 periods, range 1–35; per-teacher approved overtime overrides are set on Teachers); heavy-subject coefficient threshold; solve time limit (1–600 seconds, default 120). Current values and a note that changes apply to subsequent solves and recalculations. |
| Functions | Validate all weights and the heavy threshold as positive, and the weekly hard limit (1–35) and solve time limit (1–600 seconds) as integers; reject missing or invalid settings; save as one configuration record. Missing required settings block solving with a readiness error. Saving settings does not retroactively change published or archived scores. Lowering the weekly limit below current teacher assignments creates an H-09 shortage/overload alert until staffing or overrides are adjusted. |
| Access | Administrator · V1. |

### 5.4 Field and validation conventions

- Field limits displayed in the UI must equal the backend limits in Section 13.2; browser `maxlength`, `min`, `max` and `required` attributes are convenience, never the only enforcement.
- Dates are entered and displayed in the user's locale but transported and validated as calendar dates (`YYYY-MM-DD`). Timestamps are stored in UTC and displayed in the school's local zone.
- Blank optional numeric fields are sent as null, not zero. In particular, blank class capacity means unlimited, blank teacher daily limit means no limit and blank teacher weekly overtime override means the global weekly hard limit applies.
- Enum labels are human-readable (for example, ACTIVE → “Active”); stored values remain the canonical codes.

## 6. User journeys

Each journey starts from the login page unless stated. Alternative and failure paths are part of the journey, not exceptions to the design.

### 6.1 J1 — Login and reach Overview

| Step | Administrator action | System response | Alternative / failure |
|---|---|---|---|
| 1 | Open the application. | No valid session: open Login. | Valid session: go directly to Overview. |
| 2 | Enter username and password and submit. | Verify credentials against the seeded Administrator account; create a session; redirect to Overview or intended page. | Wrong credentials: stay on Login, show “Invalid username or password”, clear the password. Service unavailable: show retry message, keep username. |
| 3 | Use Logout from the user menu. | Session is invalidated; return to Login; protected pages redirect to Login. | A later request with the expired session receives 401 and redirects to Login. |

### 6.2 J2 — Prepare a new academic year

| Step | Administrator action | System response | Alternative / failure |
|---|---|---|---|
| 1 | In Setup, create the Academic year with label and dates. | Validate dates and label; save. | End date not after start date: field error, no save. |
| 2 | Confirm or create Levels, Streams, Subjects, Rooms and Time slots. | Store reference data; disabling a used slot is blocked. | Duplicate code/name or invalid order number: field error. |
| 3 | In Curriculum, select the year, level and stream and add entries. | Save subject, coefficient, weekly hours, optional required room type; show total weekly hours versus enabled slots. | Invalid numeric value or duplicate subject entry: rejected. |
| 4 | In Classes, create classes for the year with level, stream, optional home room and optional capacity. | Save classes; show “Unlimited” when capacity is blank. | Duplicate class name in the year: rejected. Missing home room is allowed as master data but flagged for solving. |
| 5 | In Class detail → Students, enroll students as they arrive. | Enforce one ACTIVE enrollment per year and finite capacity; update roster, active class and Overview. | Student already active elsewhere or class full: Enroll disabled/rejected with reason. |
| 6 | In Teachers, create teachers, optional daily limits, optional approved weekly overtime overrides and unavailability. | Save; weekly hours/classes start at zero and the effective weekly limit is shown. | Daily limit outside 1–7 or weekly override outside 1–35: rejected; blank daily limit means no limit; blank weekly override uses the global hard limit. |
| 7 | In Class detail → Staffing, assign a teacher to every curriculum subject. | Create active teaching assignment; update staffing coverage, teacher load and subject-shortage check. | Wrong subject, non-curriculum subject or missing teacher: rejected or shown as missing. If projected load exceeds the effective weekly limit, the dialog reports the H-09 overload and subject shortfall; add capacity or set an approved override first. |
| 8 | In Setup → Solver settings, confirm weights, weekly hard limit (default 16), heavy-subject threshold and time limit. | Validate and save settings; show any subject shortages caused by the current staffing. | Missing/invalid values: solving stays blocked with readiness notice. |

### 6.3 J3 — Generate and publish a full timetable

| Step | Administrator action | System response | Alternative / failure |
|---|---|---|---|
| 1 | In Timetables, choose New timetable; select academic year and name; accept or edit prefilled valid-from/valid-to. | Create Draft with all required lesson occurrences unplaced; open workspace. | Invalid dates: rejected. |
| 2 | Click Generate. | Run readiness checks; if they pass, start a background solve run using the stored budget (1–600 s, default 120 s), disable edits for that draft and show running state with elapsed time and Stop. | Readiness failures: no solve; show checklist with links to fix (for example missing home room or unstaffed subject). |
| 3 | Wait for completion, or click Stop to keep the best result so far. | Full result: grid filled, score and staffing check saved, unplaced count zero. | Partial result: go to J4. Stopped run: best result saved as full or partial with score/reasons. Solver error/interruption: previous draft intact, show retry. |
| 4 | Review grid and score; optionally move an unlocked lesson or lock a good lesson. | Validate hard rules H-01–H-09 on move; recompute score; locked lessons stay fixed for the next solve. | Moving locked lesson blocked; invalid move rejected without change. |
| 5 | Click Publish. | Validate completeness, hard rules and dates; publish if no conflicting published timetable. | Blocking reasons shown; draft remains editable. Overlap handled by J5. |
| 6 | Open the published timetable. | Read-only workspace; status Published; validity shown, blank valid-to interpreted as year end. | — |

### 6.4 J4 — Recover from a partial draft

| Step | Administrator action | System response | Alternative / failure |
|---|---|---|---|
| 1 | Open the partial draft. | Show best placement, score, each unplaced lesson and its reason. Publish is disabled. | — |
| 2 | Diagnose from the Unplaced panel and readiness links. | Reasons distinguish unavailable teacher slots, daily limits, room-type shortages, class-slot shortages and locked-lesson effects; the staffing check also names any subject short of teacher capacity under the hard weekly limit and by how many periods. | — |
| 3 | Fix inputs or constraints: add teachers or assign more capacity per subject, adjust unavailability/rooms/curriculum/settings, or unlock a lesson that is trapping the solution. | If inputs changed, the draft becomes stale and offers Refresh; locked-invalid placements must be unlocked. | Invalid input changes are rejected. |
| 4 | Re-run Generate or manually place unplaced lessons. | Re-solve keeps locked lessons; manual placement validates hard rules; score refreshes. | Still impossible: best partial draft saved with updated reasons; Publish stays blocked. |
| 5 | Repeat until unplaced count is zero, then publish via J3 step 5. | Complete draft becomes publishable. | — |

### 6.5 J5 — Edit a published timetable and publish the replacement

| Step | Administrator action | System response | Alternative / failure |
|---|---|---|---|
| 1 | Open the Published timetable and choose Edit as new draft. | Create a new Draft derived from the published one, copying lessons and locks; original stays Published and remains in force. | Draft creation blocked if a solve is already running on the source? (Source is read-only; no run can exist on it.) |
| 2 | Edit validity dates, name, lessons or locks; move a locked lesson only after Unlock; re-solve if needed. | Hard rules validated; score refreshed; replacement start defaults to a date after the source's valid-from. | New valid-from not later than source's valid-from can be saved as draft but cannot be published as replacement. |
| 3 | Click Publish and confirm replacement. | In one transaction: old timetable ends the day before new valid-from, becomes Archived; new Draft becomes Published. | Publish blocked if incomplete, invalid, stale, or replacement date too early; draft remains. |
| 4 | Verify history. | Old timetable read-only under Archived with retained lessons, score and absences; new timetable in force. | — |

### 6.6 J6 — Record an absence

| Step | Administrator action | System response | Alternative / failure |
|---|---|---|---|
| 1 | Open Absences and choose date, class and lesson. | Offer placed lessons from a Published or Archived timetable whose validity covers the date and whose weekday matches. | Selection not covered: reject with reason; no record. |
| 2 | View active students and existing absences for that lesson/date. | Show roster and any existing absence records. | Existing record: edit or delete it. |
| 3 | Choose a student, set JUSTIFIED or UNJUSTIFIED, add an optional note and Save. | Validate enrollment/class/year and uniqueness; save with recording Administrator and timestamp. | Duplicate or inactive/non-member enrollment: reject; keep dialog open. |
| 4 | Review list. | Absence appears; Overview counts refresh. Selected student status in the timetable is unchanged. | — |

## 7. Workflows with flowcharts

### 7.1 Reading the flowcharts

Diamonds are decisions. The normal path is the preferred outcome; alternative paths are valid choices or recoverable branches; failure paths end with no change or a corrected attempt. Every state change is performed by the backend in a transaction.

### 7.2 Enrollment workflows

#### 7.2.1 Enroll a student

```mermaid
flowchart TD
  A["Class → Students: Enroll student"] --> B["Search and select student"]
  B --> C{"Already ACTIVE in year,<br/>or finite class full?"}
  C -- "Yes" --> X["Show active class or class full;<br/>Enroll disabled"]
  C -- "No" --> D["Submit enrollment → backend rules<br/>and DB constraints (duplicate, capacity)"]
  D -- "Fail" --> Y["409: no record; refresh result"]
  D -- "Pass" --> F["Enrolled: refresh roster,<br/>active class, staffing, Overview"]
```

**Figure 7.1 — Enroll a student.** Blank class capacity never takes the “capacity reached” branch. The database remains the final guard against concurrent active enrollments.

#### 7.2.2 Change status or remove an enrollment

```mermaid
flowchart TD
  A["Class → Students: select roster row"] --> B["Choose new status:<br/>ACTIVE, PASSED, REPEATED, LEFT"]
  B --> C{"New status ACTIVE, and another ACTIVE<br/>in year or finite class full?"}
  C -- "Yes" --> X["409: keep previous status"]
  C -- "No" --> D["Save status; refresh roster,<br/>active class and Overview"]
  D --> E["Non-ACTIVE row leaves active roster;<br/>seat freed"]
```

**Figure 7.2a — Change enrollment status.** Any new status is allowed subject to the guard when the new status is ACTIVE; a non-ACTIVE status frees the seat.

```mermaid
flowchart TD
  A["Class detail → Students: select roster row"] --> B["Remove enrollment"]
  B --> C{"Any absence references<br/>this enrollment?"}
  C -- "Yes" --> X["409: blocked;<br/>suggest status change"]
  C -- "No" --> D["Confirm deletion<br/>(roster count -1)"]
  D --> E["Refresh roster, active class and Overview"]
```

**Figure 7.2b — Remove an enrollment.** Deletion is allowed only when no absence depends on the record; otherwise status change is suggested.

### 7.3 Timetabling workflow

This subsection is the functional reference for scheduling. It covers inputs, rules, feasibility checks, solving, manual edits, locking and publishing.

#### 7.3.1 Inputs and sources

| Input | Source | Use in timetabling | Required before solving |
|---|---|---|---|
| Academic year | Selected on the timetable | Scopes classes, curriculum, staffing and validity dates. | Yes |
| Classes | All classes of the academic year | Each class must receive every period of its curriculum. | Yes; at least one class and curriculum |
| Home room per class | Class master data | Fixed room for lessons without a special room-type requirement. | Yes, for every class |
| Curriculum entries | Academic year + level + stream of each class | Creates lesson occurrences equal to weekly hours; supplies coefficient and required room type. | Yes |
| Active teaching assignments | Class staffing | Identifies the teacher for every class-subject lesson occurrence. | Yes, one per curriculum entry |
| Teachers | Teacher master data | Specialty, optional hard daily limit, optional approved weekly overtime override and derived load. | Yes |
| Teacher unavailability | Teacher detail | Hard forbidden periods for that teacher. | Optional (no rows means available) |
| Rooms | Room master data | Home rooms and rooms matching required room types. | Yes when special room types are required |
| Time slots | Setup → Time slots | Allowed days/periods; disabled slots are excluded. | Yes |
| Locked lessons | Current draft | Fixed placements the solver must not move. | Optional |
| Solver settings | Setup → Solver settings | Soft-rule weights, global hard weekly teaching limit (default 16), heavy-subject coefficient threshold and solve time limit (1–600 s, default 120 s). | Yes |
| Source timetable | Published timetable used for “Edit as new draft” | Copied lessons and locks for the derived draft. | Only for derived drafts |

Each draft stores the lesson occurrences it was built from. A class's weekly period total is the sum of its curriculum entries and is never padded to a fixed target such as 30 periods (D14); in the fictional curriculum Sport is 2 periods per class per week. If curriculum, active staffing, room types or class data change after a draft is created, the draft is **stale** until refreshed; stale drafts cannot be solved or published. Published and Archived timetables are never modified by later master-data changes. Mid-year teacher changes create a new active teaching-assignment version so historical lessons still point to the teacher who taught them.

#### 7.3.2 Hard constraints

Hard constraints H-01–H-09 must never be violated in a saved manual placement, a solved placement or a publishable timetable. The solver treats them as non-negotiable. H-10 is the completeness gate for publishing.

| ID | Hard constraint | Detail |
|---|---|---|
| H-01 | One placement per lesson occurrence | Each required period is either unplaced or has exactly one enabled time slot and one room. |
| H-02 | No class clash | A class has at most one lesson in any time slot. |
| H-03 | No teacher clash | A teacher has at most one lesson in any time slot across all classes. |
| H-04 | No room clash | A room has at most one lesson in any time slot. |
| H-05 | Enabled slots only | Lessons may only use enabled time slots. |
| H-06 | Teacher unavailability | A teacher's lesson cannot be placed in a slot marked unavailable for that teacher. |
| H-07 | Room type / home room | If the curriculum entry requires a room type, the lesson must be in a room of that type. Otherwise the lesson must be in the class's home room. Room capacity is not checked. |
| H-08 | Teacher daily limit | For each teacher and day, the number of placed periods must not exceed the teacher's daily limit when one is set; blank means no daily limit. |
| H-09 | Teacher weekly limit | For each teacher, the total placed periods across all classes in the week must not exceed the teacher's effective hard weekly limit: the per-teacher approved overtime override (`max_hours_per_week`) when set, otherwise the global configurable weekly limit (default 16 periods). A teacher strictly above the effective limit is a hard-rule violation, never a soft warning; a solved or manually edited timetable may not contain one. |
| H-10 | All weekly hours placed to publish | A timetable can be Published only when every lesson occurrence is placed; otherwise it remains a partial Draft. |

#### 7.3.3 Soft rules and score

Soft rules are preferences. They never block saving a complete draft or publishing it. Their relative importance is set by configurable weights; “class gaps first, then teacher gaps” is the intended priority order for default calibration. The teacher weekly limit is hard (H-09) and is not a soft rule.

| ID | Soft rule | Intent | Configuration / open detail |
|---|---|---|---|
| S-01 | Class gaps | Minimise idle periods in a class's day; this is the first priority among soft rules. Count empty periods strictly between the first and last placed lesson of a class per day; lunch break is not modelled. | Weight configurable; working default 10 (D17). |
| S-02 | Teacher gaps | Minimise idle periods in a teacher's day; second priority. Same gap rule per teacher per day; lunch break is not modelled. | Weight configurable; working default 6 (D17). |
| S-03 | Heavy subjects early | Prefer earlier periods for lessons of heavy subjects. A subject is heavy for a curriculum entry when its coefficient is strictly greater than the configured heavy-subject coefficient threshold. The current prototype measure is `(periodNo - 1)` per placed heavy lesson. | Weight configurable (working default 4); threshold **2.5** and exact formula recorded as provisional and open for school confirmation (Q-02/Q-05). |
| S-04 | Spread subject hours | Spread the occurrences of a class-subject across different days instead of clustering them. Count `occurrenceCount - 1` for each class/subject/day with repeated occurrences. | Weight configurable; working default 3 (D17). |

The saved score records the total and each criterion's contribution (S-01–S-04) and the weights/settings snapshot. Weights and thresholds are configuration, not school rules: the working defaults 10/6/4/3 are provisional and configurable, while the S-03 threshold 2.5 and exact formula remain open for school confirmation (Q-02, Q-05).

#### 7.3.4 Feasibility and readiness checks

Checks run before a solve starts. A failed blocking check prevents the solve and shows a fixable checklist. Checks that depend on combinations of choices are left to the solver and can lead to a partial draft.

| Check | What is verified | Timing | Failure handling |
|---|---|---|---|
| TS-01 — Dataset present | Year has at least one class; each class's level/stream maps to at least one curriculum entry; required settings exist. | Before solve | Blocking readiness error with links. |
| TS-02 — Home rooms | Every class has a home room. | Before solve | Blocking; “Home room required before solving”. |
| TS-03 — Staffing coverage | Every curriculum entry of every class has one active teaching assignment with a teacher specialised in the subject. | Before solve | Blocking; list unstaffed class-subjects. |
| TS-04 — Curriculum validity | Weekly hours are positive integers; required room types exist; no duplicate curriculum entry. | Before solve | Blocking; point to Curriculum. |
| TS-05 — Class capacity of slots | For each class, total weekly hours do not exceed the number of enabled time slots. | Before solve | Blocking; reduce hours or enable slots. |
| TS-06 — Teacher aggregate capacity and weekly limit | For each teacher, assigned weekly hours do not exceed the effective hard weekly limit (per-teacher `max_hours_per_week` override or the global weekly limit, default 16) and do not exceed the total enabled, available, daily-limit-respecting capacity of that teacher. When staffing is insufficient, the check reports each affected subject and by how many periods its teacher capacity is short under the weekly hard limit. | Before solve | Blocking; add teachers, adjust assignments/availability, or set an approved per-teacher overtime override. |
| TS-07 — Room-type capacity | For each required room type, the number of periods requiring it does not exceed enabled slots × number of rooms of that type. | Before solve | Blocking; add rooms or reduce required periods. |
| TS-08 — Locked lessons | Every locked lesson is placed, in an enabled slot, in a rule-compatible room, with no clash, unavailability, daily-limit or weekly-limit violation. | Before solve and before publish | Blocking; unlock or fix conflicts. |
| TS-09 — Settings | All weights, the weekly hard limit (1–35, default 16), heavy threshold and solve time limit (1–600 s, default 120 s) are present and valid. | Before solve | Blocking; open Solver settings. |
| TS-10 — Stale draft | Lesson occurrences and active assignments still match current curriculum and staffing. | Before solve and before publish | Blocking; offer Refresh. |
| TS-11 — Combinatorial feasibility | Whether all occurrences can be placed together without clashes and with all hard rules. | During solve | Best partial draft with unplaced reasons; publish blocked. |

#### 7.3.5 Solving

```mermaid
flowchart TD
  A["Click Generate on a Draft"] --> B{"Readiness checks pass?<br/>TS-01 to TS-10"}
  B -- "No" --> B1["Show failures and fix links;<br/>no run starts"]
  B -- "Yes" --> C["Start async background run: snapshot inputs<br/>and settings; edit-lock draft (1–600 s, default 120)"]
  C --> D["Timefold builds the problem from the<br/>snapshot and searches in the background;<br/>workspace shows elapsed time and Stop"]
  D --> E{"Stop clicked,<br/>or budget reached?"}
  E -- "Stop clicked" --> F["Finish now with best result so far"]
  E -- "Budget reached" --> G["Run ends: full, partial, failed,<br/>or stale at save time"]
  F --> G
```

**Figure 7.3a — Start and solve a draft timetable.** Readiness failures start no run. A ready draft is edit-locked, snapshotted and solved asynchronously in the background with the configured budget (1–600 seconds, default 120). The Administrator may leave and return; a Stop request ends the run early with the best result found so far, which follows the same full/partial save path.

```mermaid
flowchart TD
  A["Run ends"] --> B{"Completed normally or stopped with<br/>inputs unchanged?"}
  B -- "No: error or stale" --> X["Release lock; keep prior draft;<br/>retry or refresh"]
  B -- "Yes" --> C{"All lesson occurrences<br/>placed?"}
  C -- "Yes" --> D["Save full placement and score<br/>atomically; release lock"]
  C -- "No" --> E["Save best partial, unplaced reasons<br/>and score; release lock"]
```

**Figure 7.3b — Apply the solve result.** The best full or partial result—whether from natural completion or an Administrator Stop—is saved atomically with its score and staffing diagnostics, and the edit lock is released. A partial result is saved as a usable draft with reasons, never presented as complete; failure or staleness leaves the prior draft intact.

```mermaid
flowchart TD
  A["Review grid: move or place unlocked<br/>lessons; lock/unlock; score refreshes"] --> B{"Complete and publish<br/>preconditions pass?"}
  B -- "No" --> X["Publish disabled; fix causes<br/>or re-solve"]
  B -- "Yes" --> C["Publish (Figure 7.4a)"]
```

**Figure 7.3c — Review, complete and publish a draft.** Manual edits are saved only when the resulting timetable still satisfies every hard rule, and every successful edit refreshes the saved score. Publish stays disabled until all occurrences are placed, rules pass, inputs are fresh and the draft is idle.

| Outcome | Saved draft state | Administrator sees | Next action |
|---|---|---|---|
| Full | All occurrences placed; score and staffing check saved; status remains Draft. | Full grid; zero unplaced; Publish available once dates/rules pass. | Review, lock useful lessons, publish. |
| Partial | Best placement saved; unplaced occurrences have null slot/room and a reason; score and staffing check saved. | Partial badge; Unplaced panel; Publish disabled with reasons. | Fix causes, unlock if needed, re-solve or place manually (J4). |
| Stopped early | Best result found so far saved atomically using the Full or Partial rules above; score, staffing check and unplaced reasons persisted; edit lock released; run marked stopped. | “Stopped — best result kept” notice and best grid; Publish available only if the stopped result is full. | Review the best result, re-run with more time, or continue editing. |
| Failed / interrupted | Previous draft placements and score remain unchanged; edit lock released. | Error message with trace ID and Retry. | Retry after checking service health. |
| Inputs changed during run | Result discarded; previous draft remains. | “Inputs changed during generation” notice. | Refresh draft and re-solve. |

Unplaced reasons use stable categories plus context so the Administrator knows what to change:

| Reason category | Meaning | Typical fix |
|---|---|---|
| `TEACHER_UNAVAILABLE` | Remaining candidate slots conflict with teacher unavailability. | Adjust unavailability or staffing. |
| `DAILY_LIMIT` | Teacher daily limit leaves too few usable periods. | Free periods, adjust assignment or (if confirmed) the limit. |
| `CLASS_SLOT_SHORTAGE` | Too few enabled slots remain free for the class. | Enable slots or reduce weekly hours. |
| `ROOM_TYPE_UNAVAILABLE` | No room of the required type has a free matching period. | Add rooms, free periods or adjust room requirements. |
| `LOCKED_CONFLICT` | Locked lessons occupy the positions needed for the remaining occurrence. | Unlock a lesson and re-solve. |
| `NO_COMMON_SLOT` | No single period satisfies all constraints for the occurrence. | Use the context details; adjust inputs. |

#### 7.3.6 Manual edits and locking

| Operation | Allowed when | Validation and effect |
|---|---|---|
| Move a placed lesson to another slot and/or room | Draft only; lesson is unlocked; no solve is running. | Target slot must be enabled; target room must satisfy H-07; resulting timetable must satisfy H-01 to H-09 (including the teacher's effective hard weekly limit). If any hard rule fails, reject with the conflicting lesson/teacher/room and leave the draft unchanged. On success update placements and recompute score. |
| Place an unplaced lesson | Draft only; no solve is running. | Same validation as Move, including H-09 teacher weekly limit. On success the unplaced reason is cleared and counts/score refresh. |
| Unlock a lesson | Draft only; lesson is locked. | Lock flag cleared; lesson becomes movable and eligible for solver changes. |
| Lock a lesson | Draft only; lesson is placed. | Lock flag set; next solve must keep the placement. Unplaced lessons cannot be locked. |
| Move a locked lesson | Never directly. | Reject with “Unlock this lesson before moving it”; D-11. |
| Re-run Generate | Draft only; not stale; readiness passes. | Unlocked occurrences may be rearranged; locked occurrences stay fixed. If a locked placement is invalid against current data, solving is blocked until unlocked. |
| Refresh stale draft | Draft only. | Re-sync lesson occurrences with current curriculum and active assignments; preserve placements/locks that remain hard-rule valid, unplace affected occurrences with a reason, recompute score. Never touches Published/Archived records. |
| Edit Published / Archived | Never in place. | “Edit as new draft” on Published creates a linked Draft copy (lessons and locks copied). Archived is permanently read-only. |

Manual editing is closed during an active solve run. A successful manual edit always refreshes the saved score; a failed edit changes nothing.

#### 7.3.7 Publishing, replacement and archiving

Publish is allowed only for a Draft that satisfies every gate below.

| Gate | Rule |
|---|---|
| Status | Timetable is Draft and no solve run is active for it. |
| Completeness | Zero unplaced lessons (H-10); every occurrence has a slot and room. |
| Hard rules | H-01 to H-09 revalidated at publish time, including the teacher weekly hard limit; locked lessons valid. |
| Freshness | Draft is not stale against current curriculum/active staffing. |
| Validity dates | Name present; valid-from within the academic year; valid-to blank or between valid-from and academic year end. |
| Overlap and replacement | No unresolved overlap with a Published timetable of the same year. If there is an overlapping Published timetable, the Administrator confirms replacement and the new valid-from is later than the overlapping timetable's valid-from. |

Validity conventions:

- Blank `valid_to` means the timetable runs until the end of its academic year. Effective end = `valid_to`, or the academic year's end date when blank.
- For a new, non-derived draft, valid-from and valid-to are prefilled from the academic year and can be edited before creation or while still a Draft.
- A draft derived from Published timetable P defaults its valid-from to the later of today and the day after P's valid-from, and its valid-to to P's valid-to when that is still on or after the chosen valid-from (otherwise blank). The Administrator can edit both before publishing.
- A replacement cannot start on or before P's valid-from; that would leave P no valid published interval. The system returns an explanation and keeps the draft. Retroactive/same-day handling is an open question (Q10).

```mermaid
flowchart TD
  A["Click Publish on Draft"] --> B{"Gates pass, and every overlap with a<br/>Published timetable is a confirmed replacement<br/>starting later than that timetable?"}
  B -- "No" --> X["Block or 409; list reasons;<br/>remain Draft"]
  B -- "Yes" --> C["One transaction: end overlapping old timetable<br/>the day before; archive old and derived source;<br/>publish this draft"]
  C --> D["Commit with DB exclusion guard<br/>(Figure 7.4b)"]
```

**Figure 7.4a — Validate and prepare a publication or replacement.** Publishing requires every gate and, whenever a Published timetable of the same year overlaps, a confirmed replacement that starts later than that timetable. The single transaction ends the old timetable the day before the new start, archives it and any derived source, and publishes this draft.

```mermaid
flowchart TD
  A["Publication transaction ready to commit"] --> B{"DB exclusion and commit<br/>succeed?"}
  B -- "Yes" --> C["Published: read-only;<br/>absences may link its lessons"]
  B -- "No" --> D["Rollback; 409 overlap;<br/>remain Draft"]
```

**Figure 7.4b — Commit outcome.** The database exclusion constraint is the final guard: a constraint or race failure rolls back and leaves the draft un-published and the previous Published timetable unchanged.

| Scenario | Old Published P | New Draft D | Result |
|---|---|---|---|
| First publication | None | valid-from 2026-09-06, valid-to blank | D becomes Published; runs to academic year end. |
| Replacement starting later (after P's start) | Published, valid-from 2026-09-06, valid-to blank | Derived, valid-from 2027-01-10 | P.valid-to becomes 2027-01-09; P becomes Archived; D becomes Published. |
| Replacement starting on or before P's start | Published, valid-from 2026-09-06 | valid-from 2026-09-06 | Rejected with 409; D stays Draft; Administrator chooses a later start. |
| Derived draft starting after P's existing finite end | Published, valid-to 2026-12-31 | Derived, valid-from 2027-01-10 | No overlap; P becomes Archived with its end unchanged; D becomes Published. |
| Independent, non-overlapping publication | Published, valid-to 2026-12-31 | New, valid-from 2027-01-10 | D becomes Published; P remains Published until its own end (no replacement link). |

### 7.4 Absence recording workflow

```mermaid
flowchart TD
  A["Absences: select date, class, lesson"] --> B{"Placed, date in validity,<br/>weekday matches?"}
  B -- "No" --> X["Reject with reason; no record"]
  B -- "Yes" --> C["Load ACTIVE students and<br/>existing absences"]
  C --> D{"Absence already exists<br/>for student?"}
  D -- "No" --> E["Enter JUSTIFIED/UNJUSTIFIED<br/>and optional note"]
  D -- "Yes" --> F["Edit status/note, or Delete"]
```

**Figure 7.5a — Select an eligible lesson and load the roster.** A Draft or unplaced lesson, a date outside validity, or a date on the wrong weekday is rejected; existing absences for the lesson and date are loaded for correction.

```mermaid
flowchart TD
  A["Submit new or edited absence, or Delete"] --> B{"Delete?"}
  B -- "Yes" --> C["Delete absence; refresh list and Overview"]
  B -- "No" --> D{"Enrollment in lesson class/year,<br/>ACTIVE, and no duplicate?"}
  D -- "No" --> X["409/422: show existing<br/>record or reason"]
  D -- "Yes" --> E["Save with recording Administrator<br/>and timestamp; refresh list and Overview"]
```

**Figure 7.5b — Save or delete an absence.** A new or edited absence requires an ACTIVE enrollment in the lesson's class/year and no duplicate; saving records the Administrator and timestamp, and neither save nor delete changes the timetable or score. Existing absences remain historical if the timetable is later archived.

## 8. Application states and transitions

### 8.1 Timetable lifecycle

```mermaid
stateDiagram-v2
  direction TB
  [*] --> Draft: create timetable
  Draft --> Draft: edit / solve / move / score
  Draft --> Published: publish [gates pass]
  Draft --> [*]: delete draft
  Published --> Archived: publish replacement
  Archived --> [*]
```

**Figure 8.1 — Timetable lifecycle.** A derived draft is a new record; the source remains Published until the replacement is published.

| Transition | Trigger | Guard | Side effects | Result |
|---|---|---|---|---|
| Create | New timetable or Edit as new draft | Valid year and dates for new; source Published for derived | Lesson occurrences generated/copied; score absent until evaluated | Draft |
| Draft self | Generate, manual edit, lock/unlock, refresh | Draft, no solve running for edits | Placements, unplaced reasons, score and staffing check updated | Draft |
| Draft → Published | Publish | Section 7.3.7 gates pass; no unresolved overlap | `published_at` set; read-only; eligible for absences | Published |
| Draft → removed | Delete draft | Status Draft; no solve running | Lessons and score removed with draft | Record gone |
| Published → Archived | Publish replacement | Replacement overlaps or derives from this Published record and starts later than its valid-from | `valid_to` shortened to day before replacement start when overlapping; `archived_at` set; still readable | Archived |
| Published stays Published | Validity end passes | — | UI may display “Ended”; status remains Published until archived/replaced | Published |

**Draft completeness labels** are derived from data, not stored as separate states:

| Label | Condition | Publish |
|---|---|---|
| Empty | No lesson occurrence is placed. | Disabled |
| Partial | At least one occurrence is unplaced (null slot/room with reason). | Disabled |
| Full | Every occurrence is placed and hard-valid (H-01–H-09). | Allowed when dates, freshness and replacement gates also pass. |

### 8.2 Enrollment status

```mermaid
stateDiagram-v2
  direction TB
  [*] --> Active: create enrollment
  Active --> Passed: status change
  Active --> Repeated: status change
  Active --> Left: status change
  Passed --> Active: reactivate [guard passes]
  Repeated --> Active: reactivate [guard passes]
  Left --> Active: reactivate [guard passes]
```

**Figure 8.2 — Enrollment status.** Any non-ACTIVE status may be corrected to another non-ACTIVE status without capacity or uniqueness checks; every change into ACTIVE must pass the guard.

| From | Event | Guard | Result |
|---|---|---|---|
| New | Create enrollment | Student has no ACTIVE enrollment in the year; finite class capacity not reached; no duplicate student/class pair. | ACTIVE |
| ACTIVE | Change status | Target is PASSED, REPEATED or LEFT. | Target status; active roster and active class update; seat freed. |
| PASSED / REPEATED / LEFT | Change status | Target ACTIVE requires no other ACTIVE in the year and available capacity; target non-ACTIVE is a correction. | Target status. |
| Any | Remove enrollment | No absence references this enrollment. | Record deleted. |
| Any | Remove enrollment | One or more absences reference it. | Rejected; record retained. |

### 8.3 Solver run states and session state

| Machine | States and transitions | Notes |
|---|---|---|
| Solver run (transient) | Idle → Running → Completed (full or partial) → Idle; Running → Stopping → Completed (full or partial with best result so far) → Idle; Running → Failed → Idle; Running → Interrupted → Idle. | At most one run per timetable. Runs execute in the background across navigation. Draft edits and publish are blocked while Running or Stopping. Stop ends the run early and saves the best result so far as full or partial; Failed/Interrupted leaves the previous saved draft untouched. Results are applied atomically. |
| Session | Anonymous → Authenticated on login; Authenticated → Anonymous on logout, expiry or invalid session. | Protected pages/endpoints require Authenticated; state-changing requests also require a valid CSRF token. |
| Absence status | JUSTIFIED or UNJUSTIFIED (record attribute, not a lifecycle). | Both are absences; no approval workflow in V1. |

## 9. Database design

### 9.1 Conventions

- PostgreSQL is the target database. Tables and columns use snake_case; entity names in this document are singular conceptual names.
- Primary keys are surrogate `BIGINT` identity columns unless noted. Foreign keys are indexed.
- Calendar dates use `DATE`; timestamps use `TIMESTAMPTZ` stored in UTC. Times of day use `TIME`.
- Statuses and narrow enumerations use checked `VARCHAR` values so they remain readable in SQL. Allowed values are listed in the entity catalogue.
- Schema changes are forward-only Flyway migrations. Applied `V1__init.sql` is never edited.
- Derived values (active class, staffing coverage, teacher weekly hours/classes count) are computed from stored records, not duplicated as mutable columns.
- Later-phase grades tables are not part of the V1 ERD; Section 9.6 lists them separately.

### 9.2 Entity catalogue

| Entity (table) | Purpose | Attributes | Keys and main constraints |
|---|---|---|---|
| **APP_USER** (`app_user`) | Administrator account for login and absence attribution. | `id`; `username`; `password_hash`; `role`; `enabled`; `must_change_password`; `failed_login_attempts`; `locked_until` (nullable); `password_changed_at` (nullable); `created_at` | PK `id`; UK `username`; `role` is ADMIN in V1; password stored only as a strong hash; no self-registration; `must_change_password` is true for bootstrap and after a server-side reset; `locked_until` records the temporary lockout after 5 failed logins. |
| **ACADEMIC_YEAR** (`academic_year`) | School year scoping. | `id`; `label`; `start_date`; `end_date` | PK `id`; UK `label` (max 20); CHECK `end_date > start_date`. |
| **LEVEL** (`level`) | Year group. | `id`; `name`; `order_no` | PK `id`; UK `name` (max 20), UK `order_no`; CHECK `order_no >= 1`. |
| **STREAM** (`stream`) | Study stream. | `id`; `code`; `name` | PK `id`; UK `code` (max 20); `name` max 100. |
| **SUBJECT** (`subject`) | Teachable subject. | `id`; `code`; `name` | PK `id`; UK `code` (max 20); `name` max 100. |
| **ROOM** (`room`) | Physical room. | `id`; `name`; `capacity`; `room_type` | PK `id`; UK `name` (max 50); CHECK `capacity > 0`; `room_type` from controlled list; capacity informational only. |
| **TIME_SLOT** (`time_slot`) | Weekly period grid. | `id`; `day_no`; `period_no`; `start_time`; `end_time`; `enabled` | PK `id`; UK (`day_no`, `period_no`); CHECK `day_no` 1–5 (1 = Sunday), `period_no` 1–7, `end_time > start_time`; 35 rows seeded, all enabled initially. |
| **SCHOOL_CLASS** (`school_class`) | A class in one academic year. | `id`; `name`; `level_id`; `stream_id`; `academic_year_id`; `home_room_id` (nullable); `capacity` (nullable) | PK `id`; UK (`academic_year_id`, `name`); UK (`id`, `academic_year_id`) for enrollment FK; FK level, stream, academic year, home room; CHECK `capacity IS NULL OR capacity > 0`. |
| **STUDENT** (`student`) | Person who can be enrolled. | `id`; `first_name`; `last_name`; `birth_date` (nullable); `birth_place` (nullable) | PK `id`; name lengths up to 100; birth place up to 100. |
| **ENROLLMENT** (`enrollment`) | Year-scoped student membership in a class. | `id`; `student_id`; `class_id`; `academic_year_id`; `status` | PK `id`; UK (`student_id`, `class_id`); **partial unique** (`student_id`, `academic_year_id`) WHERE `status = 'active'`; composite FK (`class_id`, `academic_year_id`) → SCHOOL_CLASS; CHECK status in `active`, `passed`, `repeated`, `left`. |
| **TEACHER** (`teacher`) | Staff member with one specialty. | `id`; `first_name`; `last_name`; `email` (nullable); `subject_id`; `max_hours_per_day` (nullable); `max_hours_per_week` (nullable) | PK `id`; UK `email` when present; UK (`id`, `subject_id`) for composite FK; CHECK `max_hours_per_day` between 1 and 7 when present; CHECK `max_hours_per_week` between 1 and 35 when present (approved overtime override; null = global weekly hard limit). |
| **TEACHER_UNAVAILABILITY** (`teacher_unavailability`) | Slots in which a teacher cannot teach. | `teacher_id`; `time_slot_id` | Composite PK (`teacher_id`, `time_slot_id`); FKs; absence of a row means available. |
| **CURRICULUM_ENTRY** (`curriculum_entry`) | Subject offering per academic year, level and stream. | `id`; `academic_year_id`; `level_id`; `stream_id`; `subject_id`; `coefficient`; `weekly_hours`; `required_room_type` (nullable) | PK `id`; UK (`academic_year_id`, `level_id`, `stream_id`, `subject_id`); CHECK `coefficient > 0`, `weekly_hours > 0`; coefficient numeric with one decimal; room type from controlled list when present. |
| **TEACHING_ASSIGNMENT** (`teaching_assignment`) | One teacher for one class-subject; versioned for history. | `id`; `class_id`; `subject_id`; `teacher_id`; `active`; `created_at`; `ended_at` (nullable) | PK `id`; **partial unique** (`class_id`, `subject_id`) WHERE `active`; composite FK (`teacher_id`, `subject_id`) → TEACHER (`id`, `subject_id`); FKs class, subject; CHECK `active` implies `ended_at IS NULL`. |
| **TIMETABLE** (`timetable`) | Year-scoped weekly timetable header. | `id`; `academic_year_id`; `name`; `valid_from`; `valid_to` (nullable); `status`; `derived_from_id` (nullable); `created_at`; `published_at` (nullable); `archived_at` (nullable); `version` | PK `id`; FK academic year; self-FK derived from; CHECK `valid_to IS NULL OR valid_to >= valid_from`; CHECK status in `draft`, `published`, `archived`; exclusion constraint on published date ranges; `version` supports optimistic concurrency. |
| **LESSON** (`lesson`) | One required period occurrence of a class-subject in a timetable. | `id`; `timetable_id`; `teaching_assignment_id`; `time_slot_id` (nullable); `room_id` (nullable); `locked`; `unplaced_reason` (nullable) | PK `id`; FK timetable (delete cascade only for Draft deletion), assignment, slot, room; partial unique (`timetable_id`, `time_slot_id`, `room_id`) where slot/room present; CHECK slot and room are both null or both present; CHECK locked only when placed; unplaced reason present exactly when unplaced. |
| **TIMETABLE_SCORE** (`timetable_score`) | Last saved evaluation of the timetable. | `timetable_id`; `total_score`; `criteria` (JSON); `settings_snapshot` (JSON); `calculated_at` | PK/FK `timetable_id` (one-to-one); cascades when a Draft is deleted. Criteria include each soft-rule measure S-01–S-04; weekly-limit compliance is a hard rule (H-09), not a score warning. |
| **SOLVER_SETTINGS** (`solver_settings`) | Singleton configuration for solving and scoring. | `id`; `class_gap_weight`; `teacher_gap_weight`; `heavy_subject_weight`; `subject_spread_weight`; `weekly_hours_limit`; `heavy_subject_coefficient_threshold`; `solve_time_limit_seconds`; `updated_at` | PK `id` with singleton check `id = 1`; weights, weekly limit and heavy threshold positive; CHECK `weekly_hours_limit BETWEEN 1 AND 35` with default 16; CHECK `solve_time_limit_seconds BETWEEN 1 AND 600` with default 120. |
| **ABSENCE** (`absence`) | Per-student, per-lesson absence on a date. | `id`; `enrollment_id`; `lesson_id`; `absence_date`; `status`; `note` (nullable); `recorded_by_user_id`; `recorded_at` | PK `id`; UK (`enrollment_id`, `lesson_id`, `absence_date`); FKs enrollment, lesson, app_user; CHECK status in `justified`, `unjustified`. Eligibility rules are validated by the service. |

### 9.3 Entity-relationship diagrams

The ERD is split into six focused views for readability. An entity repeated in later views is a context entity and carries the same catalogue definition.

```mermaid
erDiagram
  ACADEMIC_YEAR ||--o{ CURRICULUM_ENTRY : "defines"
  LEVEL ||--o{ CURRICULUM_ENTRY : "applies to"
  STREAM ||--o{ CURRICULUM_ENTRY : "applies to"
  SUBJECT ||--o{ CURRICULUM_ENTRY : "listed in"
  ACADEMIC_YEAR ||--o{ SCHOOL_CLASS : "contains"
  LEVEL ||--o{ SCHOOL_CLASS : "groups"
  STREAM ||--o{ SCHOOL_CLASS : "groups"
  ROOM |o--o{ SCHOOL_CLASS : "home room"

  ACADEMIC_YEAR {
    bigint id PK
    varchar label UK
    date start_date
    date end_date
  }
  LEVEL {
    bigint id PK
    varchar name UK
    int order_no UK
  }
  STREAM {
    bigint id PK
    varchar code UK
    varchar name
  }
  SUBJECT {
    bigint id PK
    varchar code UK
    varchar name
  }
  ROOM {
    bigint id PK
    varchar name UK
    smallint capacity
    varchar room_type
  }
  CURRICULUM_ENTRY {
    bigint id PK
    bigint academic_year_id FK
    bigint level_id FK
    bigint stream_id FK
    bigint subject_id FK
    numeric coefficient
    smallint weekly_hours
    varchar required_room_type "nullable"
  }
  SCHOOL_CLASS {
    bigint id PK
    bigint academic_year_id FK
    bigint level_id FK
    bigint stream_id FK
    bigint home_room_id FK "nullable"
    varchar name
    smallint capacity "nullable"
  }
```

**Figure 9.1 — Academic structure and curriculum ERD.** A curriculum entry is unique for an academic year, level, stream and subject. A class resolves its curriculum through its academic year, level and stream.

```mermaid
erDiagram
  STUDENT ||--o{ ENROLLMENT : "has"
  ACADEMIC_YEAR ||--o{ SCHOOL_CLASS : "contains"
  ACADEMIC_YEAR ||--o{ ENROLLMENT : "scopes"
  SCHOOL_CLASS ||--o{ ENROLLMENT : "receives"

  STUDENT {
    bigint id PK
    varchar first_name
    varchar last_name
    date birth_date "nullable"
    varchar birth_place "nullable"
  }
  ENROLLMENT {
    bigint id PK
    bigint student_id FK
    bigint class_id FK
    bigint academic_year_id FK
    varchar status
  }
  SCHOOL_CLASS {
    bigint id PK
    bigint academic_year_id FK
    varchar name
  }
  ACADEMIC_YEAR {
    bigint id PK
    varchar label UK
  }
```

**Figure 9.2 — People and enrollment ERD.** ENROLLMENT stores the class's academic year and is protected by a composite FK to SCHOOL_CLASS plus a partial unique index on `(student_id, academic_year_id)` for ACTIVE rows. A student may have historical enrollments in earlier years.

```mermaid
erDiagram
  SUBJECT ||--o{ TEACHER : "specialty of"
  TEACHER ||--o{ TEACHER_UNAVAILABILITY : "declares"
  TIME_SLOT ||--o{ TEACHER_UNAVAILABILITY : "blocked in"

  TEACHER {
    bigint id PK
    bigint subject_id FK
    varchar first_name
    varchar last_name
    varchar email "nullable"
    smallint max_hours_per_day "nullable"
  }
  SUBJECT {
    bigint id PK
    varchar code UK
    varchar name
  }
  TEACHER_UNAVAILABILITY {
    bigint teacher_id PK
    bigint time_slot_id PK
  }
  TIME_SLOT {
    bigint id PK
    smallint day_no
    smallint period_no
    boolean enabled
  }
```

**Figure 9.3 — Teachers, specialty and unavailability ERD.** Each teacher has exactly one subject specialty, enforced by the teacher's `subject_id` FK. Unavailability is an optional many-to-many set of blocked enabled time slots; the absence of a row means the teacher is available.

```mermaid
erDiagram
  TEACHER ||--o{ TEACHING_ASSIGNMENT : "teaches"
  SCHOOL_CLASS ||--o{ TEACHING_ASSIGNMENT : "staffed by"
  SUBJECT ||--o{ TEACHING_ASSIGNMENT : "subject of"

  TEACHING_ASSIGNMENT {
    bigint id PK
    bigint teacher_id FK
    bigint class_id FK
    bigint subject_id FK
    boolean active
    timestamp created_at
    timestamp ended_at "nullable"
  }
  TEACHER {
    bigint id PK
    bigint subject_id FK
    varchar first_name
    varchar last_name
  }
  SCHOOL_CLASS {
    bigint id PK
    bigint academic_year_id FK
    varchar name
  }
  SUBJECT {
    bigint id PK
    varchar code UK
    varchar name
  }
```

**Figure 9.4 — Teaching assignment ERD.** Only one TEACHING_ASSIGNMENT per class and subject may be ACTIVE, enforced by a partial unique index. TEACHING_ASSIGNMENT has a logical link to the matching CURRICULUM_ENTRY through the class's year, level, stream and subject, and a composite FK guarantees the teacher's specialty matches the subject. Assignments are versioned: ending one keeps its row for history.

```mermaid
erDiagram
  TIMETABLE ||--o{ LESSON : "contains"
  TIMETABLE |o--o| TIMETABLE_SCORE : "has current"
  TIMETABLE |o--o{ TIMETABLE : "derived from"

  TIMETABLE {
    bigint id PK
    bigint academic_year_id FK
    bigint derived_from_id FK "nullable, self"
    varchar name
    date valid_from
    date valid_to "nullable = year end"
    varchar status
    timestamp published_at "nullable"
    timestamp archived_at "nullable"
    int version
  }
  LESSON {
    bigint id PK
    bigint timetable_id FK
    bigint teaching_assignment_id FK
    bigint time_slot_id FK "nullable"
    bigint room_id FK "nullable"
    boolean locked
    varchar unplaced_reason "nullable"
  }
  TIMETABLE_SCORE {
    bigint timetable_id PK
    numeric total_score
    json criteria
    json settings_snapshot
    timestamp calculated_at
  }
```

**Figure 9.5 — Timetabling and scoring ERD.** Every weekly hour is one LESSON row; unplaced rows have null slot and room plus a reason. A Published timetable's date range is protected by an exclusion constraint. TIMETABLE_SCORE is optional until the draft is first evaluated and stores the soft-rule criteria and settings snapshot; the hard weekly limit (H-09) is validated, not stored as a soft warning. LESSON's `teaching_assignment_id`, `time_slot_id` and `room_id` reference TEACHING_ASSIGNMENT (Figure 9.4), TIME_SLOT and ROOM (Figure 9.1); those context entities are omitted here for readability.

```mermaid
erDiagram
  ENROLLMENT ||--o{ ABSENCE : "student of"
  LESSON ||--o{ ABSENCE : "occurrence basis"
  APP_USER ||--o{ ABSENCE : "records"

  ENROLLMENT {
    bigint id PK
    bigint student_id FK
    bigint class_id FK
    bigint academic_year_id FK
    varchar status
  }
  LESSON {
    bigint id PK
    bigint timetable_id FK
    bigint time_slot_id FK "nullable"
    bigint room_id FK "nullable"
  }
  APP_USER {
    bigint id PK
    varchar username UK
    varchar role
  }
  ABSENCE {
    bigint id PK
    bigint enrollment_id FK
    bigint lesson_id FK
    date absence_date
    varchar status
    varchar note "nullable"
    bigint recorded_by_user_id FK
    timestamp recorded_at
  }
```

**Figure 9.6 — Absence ERD.** An ABSENCE links one enrollment to one eligible, placed lesson occurrence on one date, and records the Administrator who entered it and when. Eligibility (Published/Archived timetable, validity, weekday, membership and ACTIVE status at creation) is enforced by the absence service, while uniqueness is enforced by the database.

### 9.4 Relationship and cardinality summary

| Relationship | Cardinality | Optionality | Notes |
|---|---|---|---|
| Academic year → Class | 1 : N | Class must exist in exactly one year. | Class name is unique inside the year. |
| Level / Stream → Class | 1 : N | Each class has exactly one level and one stream. | The pair must be relevant to curriculum; no hard-coded stream/level restriction in V1. |
| Room → Class (home room) | 1 : N | Class may have no home room until setup is complete. | Required before solving; historical classes remain valid. |
| Academic year + Level + Stream + Subject → Curriculum entry | 1 : 1 per tuple | Required for any taught pair. | Unique tuple; weekly hours and coefficient are year-scoped. |
| Academic year → Timetable | 1 : N | Zero or more drafts; published timetables non-overlapping. | At most one score per timetable. |
| Timetable → Lesson | 1 : N | Completely determined by curriculum for the year's classes. | Deleting a Draft cascades its lessons and score. |
| Timetable → Timetable (derived from) | 0..1 : N | A draft may derive from a published source. | Source and derived are separate records; history retained. |
| Student → Enrollment | 1 : N | A student may have no enrollment in a year. | At most one ACTIVE per student per year (partial unique). |
| Academic year → Enrollment | 1 : N | Enrollment carries the class's year. | Composite FK guarantees class/year match. |
| Class → Enrollment | 1 : N | Active count is limited by class capacity when set. | Historic non-active enrollments remain. |
| Subject → Teacher | 1 : N | Each teacher has exactly one subject. | Teacher subject change blocked while active assignments exist. |
| Teacher → Teaching assignment | 1 : N | Only active assignments count for staffing/load. | Historical assignments remain linked to old lessons. |
| Class + Subject → Teaching assignment | 1 : 0..1 active | Zero means unstaffed; one active assignment required for solving. | Inactive versions may exist historically. |
| Teacher ↔ Time slot (unavailability) | N : M | Optional for teacher; no row = available. | Composite PK. |
| Teaching assignment → Lesson | 1 : N | A new active assignment version replaces future lessons; old lessons keep old assignment. | Lesson count per assignment matches curriculum weekly hours. |
| Time slot → Lesson | 1 : 0..N | Placed lessons use one enabled slot. | Unplaced lessons have null slot. |
| Room → Lesson | 1 : 0..N | Placed lessons use one room. | Unplaced lessons have null room. |
| Timetable → Timetable score | 1 : 0..1 | Absent until first solve or manual scoring. | Deleted with Draft. |
| Enrollment + Lesson + Date → Absence | 1 : 0..1 | One record per tuple. | Absence is allowed only for eligible Published/Archived lessons. |
| App user → Absence (recorded by) | 1 : N | Required on every absence. | Supports future multi-user attribution. |

### 9.5 Deletion and retention policy

| Record | Delete behaviour |
|---|---|
| Draft timetable | May be deleted with its lessons and score; no absence can reference draft lessons. |
| Published / Archived timetable | Never deleted through the application. Archived records remain for history. |
| Lesson | Deleted only as part of deleting a Draft, or replaced during Refresh/unplaced sync of a Draft. Published/Archived lessons are immutable. |
| Academic year, level, stream, subject, room, class, teacher | Deletion is restricted when referenced by curriculum, classes, enrollments, assignments, lessons, absences or scores. The API returns 409 with the blocking references. |
| Student | Deletion restricted while any enrollment exists. |
| Enrollment | Deletable only while no absence references it. |
| Teaching assignment | Historical versions referenced by lessons are retained; current assignment can be ended by creating a replacement version. Unreferenced assignments may be removed. |
| Time slot | Seeded slots are not deleted; they are enabled/disabled. Disabling is restricted while any Draft or Published lesson uses the slot. |
| Curriculum entry | Deletion restricted while an active or historical teaching assignment for a matching class/subject or lessons would become orphaned. |

### 9.6 Later-phase data (not in V1 ERD)

| Area | Later entities / extensions | Status |
|---|---|---|
| Grades | Terms, assessments, grades linked to teaching assignments, terms and enrollments; grading rules, coefficients and report formulas to be designed later. | Later; detailed schema and rules are out of scope for V1. |
| Teacher/student access | User-to-teacher and user-to-student links, object-scoped permissions, audit fields. | Later. |
| Half groups | Sub-class groups, group membership, lessons assigned to groups/teachers, combined-class constraints. | Later. |
| 4-hour lab blocks | Block definitions, multi-period lesson occurrences and lab-room scheduling semantics. | Later. |

## 10. Relationships and constraints

### 10.1 Constraints enforced by the database

The database is the final line of defence. These constraints must exist in forward migrations; application validation improves messages but does not replace them.

| # | Constraint | Purpose |
|---|---|---|
| DB-01 | Unique natural keys: academic year label; level name and order number; stream code; subject code; room name; username; teacher email when present; class name within academic year; curriculum tuple (year, level, stream, subject); enrollment (student, class); absence (enrollment, lesson, date). | Prevent duplicate reference data and duplicate records. |
| DB-02 | CHECK ranges: academic year end after start; level order ≥ 1; room capacity > 0; class capacity null or > 0; curriculum coefficient > 0 and weekly hours > 0; teacher daily limit null or 1–7; teacher weekly overtime override null or 1–35; time slot day/period ranges and end after start; timetable valid-to null or ≥ valid-from; score/settings values positive; solver weekly hard limit 1–35 (default 16); solve time limit 1–600 (default 120); enum values valid. | Reject impossible values even if a service check is bypassed. |
| DB-03 | Composite FK (`class_id`, `academic_year_id`) → SCHOOL_CLASS (`id`, `academic_year_id`) on ENROLLMENT. | An enrollment cannot point to a class from another academic year. |
| DB-04 | Partial unique index on ENROLLMENT (`student_id`, `academic_year_id`) WHERE `status = 'active'`. | Enforces at most one ACTIVE enrollment per student per academic year, including under concurrent requests. |
| DB-05 | Composite FK (`teacher_id`, `subject_id`) → TEACHER (`id`, `subject_id`) on TEACHING_ASSIGNMENT. | A teacher can only be assigned to their one specialty. |
| DB-06 | Partial unique index on TEACHING_ASSIGNMENT (`class_id`, `subject_id`) WHERE `active`. | At most one current teacher per class-subject; historical versions remain possible. |
| DB-07 | Exclusion constraint on TIMETABLE: same `academic_year_id` and overlapping `daterange(valid_from, valid_to, '[]')` WHERE `status = 'published'`. A null `valid_to` is unbounded, so it behaves as “until the end of the year”. | No two Published timetables can overlap, including races. |
| DB-08 | FK `derived_from_id` on TIMETABLE referencing TIMETABLE; CHECK status in Draft/Published/Archived. | Lifecycle integrity and version lineage. |
| DB-09 | Lesson placement CHECK: `time_slot_id` and `room_id` are both null or both present; `locked` only when placed; `unplaced_reason` present exactly when unplaced. | Make partial drafts and locks structurally consistent. |
| DB-10 | Partial unique index on LESSON (`timetable_id`, `time_slot_id`, `room_id`) where slot and room are present. | Prevent double-booking a room in the same timetable. |
| DB-11 | One-to-one TIMETABLE_SCORE with PK/FK `timetable_id`; cascade from Draft timetable; restrict from user, room, slot and other referenced history. | One current saved score per timetable and clean history. |
| DB-12 | Composite primary key on TEACHER_UNAVAILABILITY (`teacher_id`, `time_slot_id`); CHECK on ABSENCE status; unique enrollment/lesson/date on ABSENCE. | Integrity of availability and absence records. |

Class and teacher non-clash, teacher unavailability, daily limits, the teacher weekly hard limit and room-type compatibility depend on joined rows. They are enforced by the scheduling service and solver on every save and publish, inside the same transaction.

### 10.2 Invariants enforced by the backend and solver

| Rule area | Invariant | Enforcement point |
|---|---|---|
| Class capacity | An ACTIVE enrollment may be created or reactivated only if class capacity is null (unlimited) or active count is below capacity. | Enrollment service with class row lock in a transaction; DB-04 catches concurrent active duplicates. |
| Enrollment year | `academic_year_id` is always taken from the class, never trusted from the client. | Enrollment service and composite FK DB-03. |
| Staffing validity | A teaching assignment requires an active curriculum entry for the class's year, level, stream and subject. | Staffing service before save; class/curriculum change validation. |
| Teacher specialty | Teacher's subject cannot change while any active assignment exists. A teacher with any assignment version cannot be deleted. | Teacher/staffing service and FK restrict. |
| Assignment history | Changing a class-subject teacher ends the active assignment version and creates a new active version; old lessons keep the old version. | Staffing service transaction and DB-06. |
| Class home room | Every class of the timetable's academic year has a home room before solving. | Scheduling readiness service (blocking). |
| Room requirement | An entry with required room type uses only matching rooms; otherwise the class home room is fixed. | Scheduling service for manual edits; solver for generation; revalidation at publish. |
| Teacher availability and daily limit | No placed lesson uses a teacher-unavailable slot; daily placed periods never exceed a non-null daily limit. | Solver hard constraints; manual edit validation; publish revalidation. |
| Teacher weekly limit and shortage reporting | Total placed weekly periods per teacher never exceed the effective hard weekly limit (per-teacher `max_hours_per_week` override or global `weekly_hours_limit`, default 16). Current assignments that exceed capacity are reported per subject with the period shortfall before solving. | Solver hard constraint H-09; readiness TS-06 and staffing shortage diagnostic; manual edit validation; publish revalidation. |
| Timetable date bounds | Valid-from and non-blank valid-to fall inside the academic year; valid-to is not before valid-from. | Timetable service; DB check for ordering; date bounds revalidated at publish. |
| Replacement | An overlapping Published timetable is ended the day before the new valid-from and archived in the same transaction; new valid-from must be later than the old valid-from. | Publish service transaction with row locks; DB-07 final guard. |
| Draft freshness | Required lesson occurrences and active assignments still match current curriculum/staffing before solve or publish. | Scheduling service (TS-10); explicit Refresh action. |
| Publish gates | Draft, idle, zero unplaced, hard rules valid, dates valid, fresh, overlap resolved with confirmation. | Publish service transaction. |
| Published immutability | No lesson, score, staffing snapshot or date may be directly edited on Published/Archived records; only archive-on-replacement changes header validity/status. | Service rejects writes; API exposes no edit route for non-drafts. |
| Solver run | At most one active run per timetable; edits/publish blocked while running; results applied atomically only if inputs remain current. | Scheduling service/run coordinator; optimistic `version` check. |
| Score freshness | Any successful solve or manual edit recomputes and saves score; settings snapshot saved with score. | Scheduling service after mutation. |
| Absence eligibility | Lesson must be placed in Published/Archived timetable; date within validity and on the lesson's weekday; enrollment belongs to lesson's class/year and is ACTIVE at recording. | Absence service; DB-12 for uniqueness. |
| Deletion safety | Master data with references, published/archived timetables, enrollments with absences and referenced assignments are not deletable. | Service checks plus FK restrict. |
| Derived views | Active class, class roster, class staffing, teacher load and Overview counts are computed from the records and selected academic year. | Query services; no duplicate mutable summary fields. |

### 10.3 Concurrency and transaction boundaries

| Operation | Transactional approach |
|---|---|
| Enroll / reactivate | Load class and lock its row or use an equivalent serialization; count ACTIVE enrollments; check year uniqueness; insert/update; commit. Partial unique indexes are the final guard and a violation maps to 409. |
| Change status / remove | Update/delete in one transaction; capacity only checked when resulting status is ACTIVE; restriction on absences for delete. |
| Staffing change | End current active assignment and create the new active version atomically; unique active index prevents two winners. Affected drafts are flagged stale by comparison at next solve/publish. |
| Generate | Start run, snapshot inputs and lock the draft for edits; persist results and unlock atomically; reject results if inputs changed or the draft version moved. |
| Manual move / lock | Short transaction loading draft with optimistic version, validating all hard rules, saving placements/score; stale version returns 409. |
| Publish / replace | Lock the new draft and any overlapping Published timetable for the year; validate gates; end/archive old; publish new; commit. Exclusion constraint resolves any race. |
| Absence create / edit | Unique key check plus unique constraint; duplicate returns 409 and points to the existing record. |

## 11. Example data (fictional)

### 11.1 Scenario

All names, dates, codes, coefficients, weekly hours, weights, thresholds and scores in this section are **fictional illustrative placeholders**. They show how records reference each other and are not official school data, recommended defaults or real curriculum values. Only rows needed for the reference walk-through are shown; a real timetable contains all classes and all lesson occurrences.

**Fictional school year:** Lycée Exemple, academic year **2026–2027**.

| ACADEMIC_YEAR | Label | Start date | End date |
|---|---|---|---|
| AY0 = 12 | 2025–2026 | 2025-09-07 | 2026-06-30 |
| AY1 = 13 | 2026–2027 | 2026-09-06 (Sunday) | 2027-06-30 |

| LEVEL | Name | Order no | STREAM | Code | Name | SUBJECT | Code | Name |
|---|---|---|---|---|---|---|---|---|
| L1 = 1 | 1AS | 1 | ST1 = 1 | TC_ST | Tronc commun Sciences et Technologie | SUB1 = 1 | MATH | Mathématiques |
| L2 = 2 | 2AS | 2 | ST2 = 2 | TC_L | Tronc commun Lettres | SUB2 = 2 | PHY | Sciences physiques |
| L3 = 3 | 3AS | 3 | ST3 = 3 | MATH | Mathématiques | SUB3 = 3 | TECH | Technologie |
| — | — | — | — | — | — | SUB4 = 4 | ANG | Anglais |
| — | — | — | — | — | — | SUB5 = 5 | SPORT | Sport |

### 11.2 Rooms, time slots and solver settings

| ROOM | Name | Capacity (informational) | Room type |
|---|---|---|---|
| R1 = 1 | Salle 101 | 36 | classroom |
| R2 = 2 | Labo 1 | 24 | lab |
| R3 = 3 | Salle 102 | 40 | classroom |
| R4 = 4 | Info 1 | 30 | computer_room |

| TIME_SLOT | Day / period | Time | Enabled | Note |
|---|---|---|---|---|
| TS1 = 1 | Sunday / P1 | 08:00–09:00 | true | — |
| TS2 = 2 | Sunday / P2 | 09:00–09:55 | true | — |
| TS8 = 8 | Monday / P1 | 08:00–09:00 | true | — |
| TS9 = 9 | Monday / P2 | 09:00–09:55 | true | — |
| TS11 = 11 | Monday / P4 | 11:00–12:00 | true | — |
| TS12 = 12 | Monday / P5 | 13:00–14:00 | true | — |
| TS15 = 15 | Tuesday / P1 | 08:00–09:00 | true | — |
| TS16 = 16 | Tuesday / P2 | 09:00–09:55 | true | — |
| TS35 = 35 | Thursday / P7 | 15:00–16:00 | **false** | Illustrates a switched-off slot; other slots omitted. |

| SOLVER_SETTINGS | Values (fictional placeholders) |
|---|---|
| `class_gap_weight` | 10 |
| `teacher_gap_weight` | 6 |
| `heavy_subject_weight` | 4 |
| `subject_spread_weight` | 3 |
| `weekly_hours_limit` | 16 (hard global default) |
| `heavy_subject_coefficient_threshold` | 2.5 (provisional working value; school confirmation open) |
| `solve_time_limit_seconds` | 120 (default; configurable 1–600) |

### 11.3 Classes and curriculum

| SCHOOL_CLASS | Name | Year | Level | Stream | Home room | Capacity |
|---|---|---|---|---|---|---|
| C0 = 10 | 1AS ST 0 | AY0 (12) | L1 (1) | ST1 (1) | R1 (1) | 40 |
| C1 = 11 | 1AS ST 1 | AY1 (13) | L1 (1) | ST1 (1) | R1 (1) | 40 |
| C2 = 12 | 1AS ST 2 | AY1 (13) | L1 (1) | ST1 (1) | R3 (3) | NULL (unlimited) |

| CURRICULUM_ENTRY | Year | Level | Stream | Subject | Coefficient | Weekly hours | Required room type |
|---|---|---|---|---|---|---|---|
| CE1 = 21 | AY1 (13) | L1 (1) | ST1 (1) | SUB1 MATH | 3.0 | 4 | NULL |
| CE2 = 22 | AY1 (13) | L1 (1) | ST1 (1) | SUB2 PHY | 2.0 | 2 | lab |
| CE3 = 23 | AY1 (13) | L1 (1) | ST1 (1) | SUB3 TECH | 1.0 | 2 | computer_room |
| CE4 = 24 | AY1 (13) | L1 (1) | ST1 (1) | SUB4 ANG | 1.0 | 2 | NULL |
| CE6 = 25 | AY1 (13) | L1 (1) | ST1 (1) | SUB5 SPORT | 1.0 | 2 | NULL |
| CE5 = 20 | AY0 (12) | L1 (1) | ST1 (1) | SUB1 MATH | 3.0 | 4 | NULL |

Classes C1 and C2 both resolve curriculum entries CE1–CE4 and CE6, giving 12 weekly hours each: 4 MATH (no special room), 2 PHY (lab), 2 TECH (computer_room), 2 ANG (no special room), 2 SPORT (no special room). SPORT is 2 periods per week (D14); the total is not padded to 30 hours. CE5 belongs to the previous year and does not affect AY1. With provisional threshold 2.5 (open for school confirmation), MATH (3.0) is heavy; PHY (2.0) is not.

### 11.4 Students, enrollments, teachers, unavailability and staffing

| STUDENT | Name | Birth date | Birth place |
|---|---|---|---|
| S1 = 101 | Amine Exemple | 2010-04-12 | Alger |
| S2 = 102 | Bahia Exemple | 2010-07-03 | Blida |
| S3 = 103 | Karim Exemple | 2009-11-21 | Alger |

| ENROLLMENT | Student | Class | Academic year | Status | Reading |
|---|---|---|---|---|---|
| E0 = 300 | S1 (101) | C0 (10) | AY0 (12) | passed | Historical enrollment; not active. |
| E1 = 301 | S1 (101) | C1 (11) | AY1 (13) | **active** | S1's active class in AY1 is C1. |
| E2 = 302 | S2 (102) | C2 (12) | AY1 (13) | **active** | S2's active class in AY1 is C2. |
| E3 = 303 | S3 (103) | C2 (12) | AY1 (13) | left | Freed a seat; S3 has no active class in AY1. |

Student S1 has at most one ACTIVE enrollment per year: E0 is past, E1 is active. C2 has blank capacity, so its active count is not limited.

| TEACHER | Name | Email | Subject | Daily max hours | Weekly override |
|---|---|---|---|---|---|
| T1 = 1 | M. Exemple | t1@example.test | SUB1 MATH | 4 | NULL (global 16) |
| T2 = 2 | Mme Exemple | t2@example.test | SUB2 PHY | NULL (no limit) | NULL (global 16) |
| T3 = 3 | M. Exemple-Deux | t3@example.test | SUB3 TECH | 3 | NULL (global 16) |
| T4 = 4 | Mme Exemple-Deux | t4@example.test | SUB4 ANG | NULL (no limit) | NULL (global 16) |
| T5 = 5 | M. Exemple-Trois | t5@example.test | SUB5 SPORT | NULL (no limit) | NULL (global 16) |

| TEACHER_UNAVAILABILITY | Teacher | Time slot | Meaning |
|---|---|---|---|
| UN1 | T1 (1) | TS8 (8) | T1 unavailable Monday P1. |
| UN2 | T1 (1) | TS15 (15) | T1 unavailable Tuesday P1. |

| TEACHING_ASSIGNMENT | Teacher | Class | Subject | Active | Ended at | Matches curriculum |
|---|---|---|---|---|---|---|
| TA1 = 41 | T1 (1) | C1 (11) | SUB1 MATH | true | NULL | CE1 |
| TA2 = 42 | T2 (2) | C1 (11) | SUB2 PHY | true | NULL | CE2 |
| TA3 = 43 | T3 (3) | C1 (11) | SUB3 TECH | true | NULL | CE3 |
| TA4 = 44 | T4 (4) | C1 (11) | SUB4 ANG | true | NULL | CE4 |
| TA5 = 45 | T1 (1) | C2 (12) | SUB1 MATH | true | NULL | CE1 |
| TA6 = 46 | T2 (2) | C2 (12) | SUB2 PHY | true | NULL | CE2 |
| TA7 = 47 | T3 (3) | C2 (12) | SUB3 TECH | true | NULL | CE3 |
| TA8 = 48 | T4 (4) | C2 (12) | SUB4 ANG | true | NULL | CE4 |
| TA9 = 49 | T5 (5) | C1 (11) | SUB5 SPORT | true | NULL | CE6 |
| TA10 = 50 | T5 (5) | C2 (12) | SUB5 SPORT | true | NULL | CE6 |

Only one active assignment exists per class-subject. Assignments for other classes are omitted. T1 teaches MATH in C1 and C2: 4 + 4 = 8 weekly hours across 2 classes, within the global hard weekly limit of 16 (H-09); T5 teaches SPORT for 4 weekly hours, also within 16. Per-teacher `max_hours_per_week` overrides are optional approved overtime and are NULL here, so the global limit applies to every teacher.

### 11.5 Timetables, lessons, score and absence

| TIMETABLE | Name | Year | valid_from | valid_to | Status | derived_from | Published at | Archived at |
|---|---|---|---|---|---|---|---|---|
| TT1 = 501 | Timetable A 2026–2027 | AY1 (13) | 2026-09-06 | NULL (year end) | **published** | NULL | 2026-09-05 18:00 | NULL |
| TT2 = 502 | Timetable A revision | AY1 (13) | 2027-01-10 | NULL (year end) | **draft** | TT1 (501) | NULL | NULL |

| LESSON | Timetable | Teaching assignment | Time slot | Room | Locked | Unplaced reason | Reading |
|---|---|---|---|---|---|---|---|
| L1 = 701 | TT1 (501) | TA1 (41) | TS1 (1) | R1 (1) | true | NULL | C1 MATH, Sunday P1, home room, locked. |
| L2 = 702 | TT1 (501) | TA5 (45) | TS2 (2) | R3 (3) | false | NULL | C2 MATH, Sunday P2, home room. |
| L3 = 703 | TT1 (501) | TA2 (42) | TS8 (8) | R2 (2) | false | NULL | C1 PHY, Monday P1, lab. |
| L4 = 704 | TT1 (501) | TA6 (46) | TS9 (9) | R2 (2) | false | NULL | C2 PHY, Monday P2, lab. |
| L5 = 705 | TT1 (501) | TA7 (47) | TS11 (11) | R4 (4) | false | NULL | C1 TECH, Monday P4, computer room. |
| L6 = 706 | TT1 (501) | TA8 (48) | TS12 (12) | R4 (4) | false | NULL | C2 TECH, Monday P5, computer room. |
| L7 = 707 | TT1 (501) | TA4 (44) | TS15 (15) | R1 (1) | false | NULL | C1 ANG, Tuesday P1, home room. |
| L8 = 708 | TT1 (501) | TA3 (43) | TS16 (16) | R3 (3) | false | NULL | C2 ANG, Tuesday P2, home room. |
| L9 = 709 | TT2 (502) | TA1 (41) | TS1 (1) | R1 (1) | true | NULL | Copied from TT1 into the derived draft. |

Only 8 of TT1's 24 lesson occurrences are shown (two classes × 12 hours); all other occurrences exist and are placed. L9 illustrates one copied lesson in TT2; the remaining occurrences are copied similarly.

| TIMETABLE_SCORE | Timetable | total_score (fictional) | criteria JSON (fictional units) | calculated_at |
|---|---|---|---|---|
| SC1 = TT1 (501) | TT1 | 38 | class_gaps: 2; teacher_gaps: 3; heavy_subject_earliness: 1; subject_spread: 0 | 2026-09-05 17:58 |

The score is saved with a snapshot of the placeholder settings. TT2 has no separately shown score until it is evaluated again. Weekly-limit compliance is not part of the score: H-09 is a hard rule and a violating timetable cannot be saved or published.

| ABSENCE | Enrollment | Lesson | Date | Status | Note | Recorded by | Recorded at |
|---|---|---|---|---|---|---|---|
| AB1 = 901 | E1 (301) | L1 (701) | 2026-09-13 (Sunday) | justified | Fictional: medical appointment | U1 (1) | 2026-09-13 08:10 |

AB1 is valid because L1 is placed in Published TT1, 2026-09-13 lies in TT1's effective validity (2026-09-06 to 2027-06-30), that date is a Sunday matching TS1, and E1 is an ACTIVE enrollment in L1's class C1. The absence does not alter TT1's lessons or score.

### 11.6 Reference walk-through and derived views

**Reference path:** S1 → E1 (ACTIVE) → C1 → (AY1, 1AS, TC_ST) → CE1–CE4 and CE6 → active assignments TA1–TA4 and TA9 → teachers T1–T5; C1 lessons feed TT1; TT1's L1 is the basis of AB1. S2 follows the same path through E2 and C2. S3's E3 is LEFT, so S3 has no active class in AY1.

| View | Derived result from the example |
|---|---|
| Active class of S1 in AY1 | C1 (“1AS ST 1”); S2 → C2 (“1AS ST 2”); S3 → none. |
| Class roster of C1 | ACTIVE enrollments of C1: S1 (sample subset). |
| Class staffing of C1 | CE1 MATH 3.0 / 4h → T1 (TA1); CE2 PHY 2.0 / 2h → T2 (TA2); CE3 TECH 1.0 / 2h → T3 (TA3); CE4 ANG 1.0 / 2h → T4 (TA4); CE6 SPORT 1.0 / 2h → T5 (TA9). |
| Teacher load in AY1 (sample) | T1: 8 weekly hours, 2 classes; T2: 4 hours, 2 classes; T3: 4 hours, 2 classes; T4: 4 hours, 2 classes; T5: 4 hours, 2 classes. |
| Weekly hard-limit check | Effective limit is 16 for every teacher (global default, no overrides); highest load is T1 at 8h ≤ 16, so all subjects have sufficient capacity and no H-09 violation or shortage exists. |
| Current published timetable in AY1 | TT1; validity 2026-09-06 until year end. TT2 is an open derived draft. |
| Absence AB1 | Linked to E1 and L1 on 2026-09-13; survives later enrollment status changes and blocks deletion of E1. |

## 12. Data flow with sequence diagrams

### 12.1 Login and session

```mermaid
sequenceDiagram
  actor A as Administrator
  participant S as React SPA
  participant API as Backend auth
  participant DB as PostgreSQL
  A->>S: Open application
  S->>API: GET session probe
  API-->>S: 401 not authenticated
  S-->>A: Show Login page
  A->>S: Submit username and password
  S->>API: POST login credentials
  API->>DB: Load account by username
  DB-->>API: Account row or none
  alt Credentials valid and account enabled
    API->>API: Verify hash · create session · set cookie and CSRF token
    API-->>S: 200 profile and session cookie
    S-->>A: Open Overview
  else Invalid credentials or disabled account
    API-->>S: 401 generic invalid-credentials error
    S-->>A: Stay on Login · clear password · show error
  end
```

**Figure 12.1 — Login and session flow.** The session cookie is HttpOnly; state-changing requests also carry a CSRF token. Credentials and hashes never appear in logs or responses.

### 12.2 Enroll a student

```mermaid
sequenceDiagram
  actor A as Administrator
  participant S as React SPA
  participant API as Enrollment service
  participant DB as PostgreSQL
  A->>S: Select student and class, Enroll
  S->>API: POST enrollment
  API->>DB: Lock class, load student, class, year
  DB-->>API: Records
  API->>API: Check duplicate, one ACTIVE/year, capacity
  alt Rule fails or unique violation
    API->>DB: ROLLBACK
    API-->>S: 409 conflict with reason
    S-->>A: Show reason, refresh results and roster
  else Rules pass
    API->>DB: INSERT ACTIVE enrollment, COMMIT
    DB-->>API: enrollmentId
    API-->>S: 201 enrollmentId and roster
    S-->>A: Refresh roster, active class, Overview
  end
```

**Figure 12.2 — Enroll a student.** The class row lock serializes capacity checks; the partial unique index on active enrollments remains the final guard against concurrent requests.

### 12.3 Generate a timetable

```mermaid
sequenceDiagram
  actor A as Administrator
  participant S as React SPA
  participant API as Scheduling service
  participant DB as PostgreSQL
  participant SOL as Timefold Solver
  A->>S: Click Generate
  S->>API: POST solve
  API->>DB: Load draft and inputs
  DB-->>API: Data
  API->>API: Readiness checks TS-01 to TS-10
  alt Blocking failure
    API-->>S: 422 failures
    S-->>A: Show blockers · no run
  else Ready
    API->>DB: Snapshot · edit-lock · create run
    API->>SOL: Start asynchronous background solve (stored budget, default 120 s)
    API-->>S: 202 RUNNING
    S-->>A: Running · elapsed time · edits disabled · Stop available
    opt Administrator clicks Stop
      A->>S: Stop
      S->>API: POST solve/stop
      API->>SOL: Request early termination
      SOL-->>API: Best result found so far
      API->>API: Apply best result through Figure 12.3b
    end
  end
```

**Figure 12.3a — Start a timetable generation.** A blocking readiness failure returns 422 and starts no run. Otherwise the service snapshots inputs and settings, edit-locks the draft and returns 202. Timefold then runs asynchronously in the background with the stored budget (1–600 seconds, default 120); the browser polls the solve-status endpoint for RUNNING and elapsed time without holding a long request open, and navigation away does not cancel the run. A Stop request asks the solver to finish early with the best result found so far and sends it through the same application path as Figure 12.3b.

```mermaid
sequenceDiagram
  actor A as Administrator
  participant S as React SPA
  participant API as Scheduling service
  participant DB as PostgreSQL
  participant SOL as Timefold Solver
  SOL-->>API: Best solution (full or partial) and score
  alt Full placement (completed or stopped)
    API->>DB: If inputs current: save all, score · unlock · COMMIT
    API-->>S: COMPLETED_FULL and score (stopped flag if stopped early)
    S-->>A: Full grid · Publish available
  else Partial placement (completed or stopped)
    API->>DB: Save best partial, reasons, score · unlock · COMMIT
    API-->>S: COMPLETED_PARTIAL and unplaced list (stopped flag if stopped early)
    S-->>A: Partial draft · Publish disabled
  else Error, interruption or stale inputs
    API->>API: Release lock · keep previous draft
    API-->>S: FAILED or STALE with trace ID
    S-->>A: Retry or refresh · prior draft intact
  end
```

**Figure 12.3b — Apply the solve result.** The best full or partial result—whether from natural completion or an Administrator Stop—is saved atomically with its score and staffing diagnostics, and the edit lock is released. If inputs changed during the run, the result is discarded as stale; errors and unexpected interruptions leave the previous draft intact. The SPA refreshes the workspace from the polled terminal state (COMPLETED_FULL, COMPLETED_PARTIAL, FAILED or STALE; a stopped run carries a stopped flag) and enables Publish only for a complete draft.

### 12.4 Publish or replace a timetable

```mermaid
sequenceDiagram
  actor A as Administrator
  participant S as React SPA
  participant API as Scheduling service
  participant DB as PostgreSQL
  A->>S: Click Publish · confirm replacement if needed
  S->>API: POST publish (confirmReplace)
  API->>DB: BEGIN · lock draft and overlapping Published
  DB-->>API: Draft, Published, lessons
  API->>API: Check gates, dates and confirmation
  alt Gate fails
    API->>DB: ROLLBACK
    API-->>S: 409 or 422 with reasons
    S-->>A: Remain Draft · fix reasons
  else Gates pass
    API->>DB: End old · archive old/source · publish · COMMIT
    DB-->>API: Published row or constraint violation
    API-->>S: 200, or 409 on overlap conflict
    S-->>A: Read-only workspace, or remain Draft
  end
```

**Figure 12.4 — Publish or replace a timetable.** Ending/archiving the old Published timetable and publishing the new one occur in one transaction; the database exclusion constraint is the final guard against overlapping published dates, and any constraint violation or race rolls the whole transaction back with a 409 overlap conflict.

## 13. Numbered business rules

These rules are normative for the backend. **Enforcement** indicates where a rule is primarily guaranteed: `DB` (database constraint), `Service` (application transaction/validation) or `Solver` (Timefold hard/soft constraint). Every rule is V1 unless marked otherwise. Error codes in this section are stable identifiers for UI handling.

### 13.1 Identity and access

| ID | Rule | Enforcement |
|---|---|---|
| BR-A01 | Every page and API endpoint except login and the session probe requires an authenticated session. Unauthenticated API calls return 401; protected pages redirect to Login and preserve the intended destination. | Service / security filter |
| BR-A02 | Exactly one Administrator account exists in V1. On first startup, if absent, it is created from environment configuration; the password is stored only as a strong one-way hash (bcrypt) and never logged or returned. The initial password must meet the password policy (12–128 characters with uppercase, lowercase, digit and symbol, no whitespace, not containing the username) and must be changed at first login. Missing or weak bootstrap values fail startup when no account exists; once the account exists the bootstrap values are ignored and the initial-password variable may be removed. There is no self-registration or user-management page in V1. | Service / DB |
| BR-A03 | Every V1 application operation requires the ADMIN role. Authorization is deny-by-default and enforced on the backend; 403 is returned to an authenticated principal lacking the role. | Security filter |
| BR-A04 | State-changing requests require a valid CSRF token; the CSRF cookie is SameSite and Secure when session cookies are secure. The session cookie is HttpOnly, SameSite and Secure in HTTPS/production. Logout invalidates the session immediately. After 5 consecutive failed logins the account is locked for 15 minutes; a successful login resets the failure count. A server-side reset sets a temporary password, clears the failure count and lockout, and forces a password change at the next login. Changing or resetting the password invalidates existing sessions on their next request. | Security filter / Service |
| BR-A05 | Teacher and student roles have no access in V1. When added Later, their permissions are explicitly scoped and never include Administrator operations by default. | Later |

### 13.2 Academic setup

| ID | Rule | Enforcement |
|---|---|---|
| BR-B01 | Academic year label is required, unique and at most 20 characters; end date must be after start date. | DB + Service |
| BR-B02 | Level name is required, unique and at most 20 characters; order number is an integer ≥ 1 and unique. `orderNo = 0` is invalid. | DB + Service |
| BR-B03 | Stream and subject codes are required, unique and at most 20 characters; names are required and at most 100 characters. | DB + Service |
| BR-B04 | Room name is required, unique and at most 50 characters; capacity is a required integer ≥ 1; room type is required, at most 30 characters and belongs to the controlled room-type list. Room capacity is informational only. | DB + Service |
| BR-B05 | Thirty-five time slots exist for Sunday–Thursday (day numbers 1–5) and periods 1–7, with the confirmed times in Section 1.4; day+period is unique and end time is after start time. Slots are initially enabled. | DB seed + Service |
| BR-B06 | The Administrator may enable or disable a time slot. A slot cannot be disabled while any Draft or Published timetable has a placed lesson in it. Archived history is unaffected. Disabled slots are excluded from solving and manual placement. | Service |
| BR-B07 | A level, stream, subject, room, academic year or class referenced by curriculum, classes, enrollments, assignments, lessons, absences or scores cannot be deleted; the backend returns 409 with the blocking reference. | DB restrict + Service |
| BR-B08 | Room types come from a controlled list; the exact official vocabulary is confirmed with the school. Existing schema candidates are `classroom`, `lab`, `computer_room`, `gym` and must not be treated as final without confirmation. | Service |

### 13.3 Curriculum

| ID | Rule | Enforcement |
|---|---|---|
| BR-C01 | A curriculum entry is unique for (academic year, level, stream, subject). Coefficient is numeric with up to one decimal and must be positive; weekly hours must be a positive integer; required room type is optional and, when present, from the controlled room-type list. | DB + Service |
| BR-C02 | Lab hours are part of `weekly_hours`. One weekly hour equals one period. V1 stores no separate lab-hour quantity and creates no multi-period lab blocks. | Service / data model |
| BR-C03 | A class resolves its curriculum through its academic year, level and stream. Curriculum changes never mutate Published or Archived timetables; they can make Drafts stale. | Service |
| BR-C04 | A teaching assignment is allowed only when the subject has a curriculum entry for the class's academic year, level and stream. A curriculum entry cannot be deleted while a matching class-subject assignment or lesson exists. | Service + DB restrict |
| BR-C05 | If a curriculum entry has a required room type, every lesson occurrence of that entry must use a room of that type; if it has none, every occurrence uses the class's home room. V1 applies this rule uniformly to all hours of the entry; splitting a subject between home room and lab is an open question (Q5). | Solver + Service |
| BR-C06 | Total weekly hours of a class above its enabled-slot count are allowed to be saved as master data but block readiness and solving (TS-05); the Curriculum page and Overview show the overage. | Service |

### 13.4 Classes, students and enrollment

| ID | Rule | Enforcement |
|---|---|---|
| BR-D01 | A class belongs to exactly one academic year, level and stream; name is required and unique within the academic year (max 50); capacity is blank/null (unlimited) or a positive integer; home room is optional at save but required before solving. | DB + Service |
| BR-D02 | An enrollment stores student, class and the class's academic year, with status one of ACTIVE, PASSED, REPEATED or LEFT (default ACTIVE). Student + class is unique. `academic_year_id` must match the class's year. | DB + Service |
| BR-D03 | **At most one ACTIVE enrollment per student per academic year** is guaranteed by the database partial unique index, including under concurrent requests. A second concurrent request receives 409. | DB |
| BR-D04 | Creating or reactivating an ACTIVE enrollment requires: no other ACTIVE enrollment for the student in the same academic year, and (when class capacity is not null) active count below capacity. Null capacity is unlimited. Capacity checks count ACTIVE enrollments only and run in a transaction that serializes on the class. | Service + DB |
| BR-D05 | Status may be changed to any valid status. Any change resulting in ACTIVE must pass BR-D04 excluding the current record. Changing from ACTIVE to another status is not blocked by capacity and releases the active seat. | Service |
| BR-D06 | Removing an enrollment deletes the record only if no absence references it. If absences exist, deletion is blocked with 409 and the Administrator is advised to change status instead. | Service + DB restrict |
| BR-D07 | A student with any enrollment cannot be deleted. A class with enrollments, teaching assignments, lessons or absences cannot be deleted. | DB restrict + Service |
| BR-D08 | **Active class** for a student and academic year is the class of their ACTIVE enrollment in that year, or null/none when absent. The class roster lists ACTIVE enrollments only. Both update immediately after status, enrollment or class changes. | Service read model |
| BR-D09 | Class capacity is enforced only for enrollment/reactivation, never as a solver constraint. Room capacity is never checked by enrollment or solving. | Service / Solver |
| BR-D10 | Student, class and academic year of an existing enrollment are immutable; only status changes are allowed. A correction that needs a different student/class is made by removing and recreating the enrollment subject to BR-D06 and the active-enrollment rules. | Service |

### 13.5 Teachers and staffing

| ID | Rule | Enforcement |
|---|---|---|
| BR-E01 | A teacher has required first/last names (max 100 each), an optional valid email (max 150, unique when present), exactly one subject specialty, an optional hard daily limit between 1 and 7 (blank = no limit), and an optional approved weekly overtime override `max_hours_per_week` between 1 and 35 (blank = global weekly hard limit). | DB + Service |
| BR-E02 | A teaching assignment requires a teacher specialised in the assigned subject (composite FK), a class, and a subject present in that class's curriculum. At most one ACTIVE assignment may exist per class-subject. | DB + Service |
| BR-E03 | A teacher's subject cannot be changed while any active assignment exists for the current subject. A teacher with any assignment version cannot be deleted. | Service + DB restrict |
| BR-E04 | Changing the teacher of a class-subject ends the current active assignment (`active = false`, `ended_at` set) and creates a new active assignment version in one transaction. Old lessons keep the old assignment; affected Drafts become stale; Published and Archived lessons are unchanged. | Service + DB-06 |
| BR-E05 | A teacher-unavailability row forbids that teacher from teaching in that time slot. No row means available. Duplicate rows for the same teacher and slot are rejected. | DB + Service + Solver |
| BR-E06 | The per-teacher daily hour limit is hard across all classes and periods on the same day when set; blank imposes no daily limit. | Solver + Service |
| BR-E07 | The weekly teaching-hour limit is **hard**. The global limit is configurable (default 16 periods/week, range 1–35); each teacher may have an approved `max_hours_per_week` override (1–35). A teacher's effective weekly limit is the override when present, otherwise the global limit. No solved, manually edited or published timetable may place a teacher above the effective limit (H-09); exceeding it blocks the placement/publish rather than producing a warning. | DB + Solver + Service |
| BR-E08 | Teacher `weeklyHours` for an academic year is the sum of `weekly_hours` of curriculum entries across the teacher's ACTIVE assignments; `classesCount` is the number of distinct classes among those active assignments. Both are derived and year-scoped. | Service read model |
| BR-E09 | Class staffing rows are the class's curriculum entries left-joined to the active teaching assignment for the class-subject; each row exposes assignmentId (nullable), coefficient, weekly hours and assigned teacher. Unstaffed subjects have no assignmentId and block readiness. | Service read model |
| BR-E10 | Inactive assignment versions never contribute to current staffing or teacher load; they remain only as history for lessons and published/archived records. | Service |
| BR-E11 | Staffing shortage diagnostic: for each subject, required weekly periods are compared with teacher capacity under effective hard weekly limits, accounting for teachers whose current assignments exceed their limit. When capacity is insufficient, the system reports the subject and the number of periods that cannot be placed without violating H-09. The diagnostic is shown in readiness/staffing checks and the timetable workspace. | Service + Solver diagnostic |

### 13.6 Timetables: identity, lifecycle and dates

| ID | Rule | Enforcement |
|---|---|---|
| BR-F01 | A timetable belongs to exactly one academic year, has a required name of at most 100 characters, status DRAFT by default, optional derived-from link, created/published/archived timestamps and an optimistic version. | DB + Service |
| BR-F02 | Validity: `valid_from` is required, within the academic year, and not after `valid_to` when present; non-null `valid_to` must be within the academic year; blank `valid_to` means until the academic year's end. New-timetable dates are prefilled from the year and editable; derived drafts default as in Section 7.3.7. | Service + DB ordering check |
| BR-F03 | Only Draft, Published and Archived statuses exist. Drafts are editable/deletable; Published and Archived timetables are read-only and never deleted. Editing a Published timetable creates a new Draft derived from it (copying lessons and locks); the source remains Published until replacement is published. | DB + Service |
| BR-F04 | Published timetables of the same academic year must never overlap in effective date range. The database exclusion constraint enforces this; a publish blocked by it returns 409. | DB |
| BR-F05 | Publishing requires: Draft status; no solve running; zero unplaced lessons (H-10); hard rules H-01–H-09 valid (including the teacher weekly hard limit); draft fresh; dates valid; and any overlap with a Published timetable resolved by explicit replacement confirmation. A partial draft can never be published. | Service |
| BR-F06 | On replacement publication of Draft D over overlapping Published timetable P: `D.valid_from` must be strictly later than `P.valid_from`; P's `valid_to` becomes the day before `D.valid_from`, P becomes Archived with `archived_at`, and D becomes Published in the same transaction. If D derives from a still-Published source with no overlap, that source is archived with its validity unchanged. Archived records retain lessons, score and absences. A replacement starting on or before P's valid-from returns 409. | Service + DB |
| BR-F07 | Every curriculum entry of every class in the timetable's academic year requires exactly `weekly_hours` lesson occurrences, each representing one period. Occurrences are generated at draft creation/refresh; every required hour has a row even when unplaced. | Service |

### 13.7 Timetables: hard rules, soft rules and scores

| ID | Rule | Enforcement |
|---|---|---|
| BR-F08 | No class clash: in one timetable, a class has at most one placed lesson per time slot. | Solver + Service |
| BR-F09 | No teacher clash: in one timetable, a teacher has at most one placed lesson per time slot across all classes and assignments. | Solver + Service |
| BR-F10 | No room clash: in one timetable, a room has at most one placed lesson per time slot. A placed lesson has one time slot and one room; unplaced lessons have both null. | DB unique + Solver + Service |
| BR-F11 | A placed lesson cannot use a time slot marked unavailable for its teacher. | Solver + Service |
| BR-F12 | Room rule: a lesson whose curriculum entry has a required room type uses a room of that type; otherwise it uses the class's home room. Every class must have a home room before solving. Room capacity is not checked. | Solver + Service |
| BR-F13 | For each teacher and day, placed periods cannot exceed the teacher's non-null daily limit (H-08). For each teacher across the week, total placed periods cannot exceed the effective hard weekly limit: per-teacher `max_hours_per_week` override or global `weekly_hours_limit` (default 16) (H-09). | Solver + Service |
| BR-F14 | Only enabled time slots may hold placed lessons. | Solver + Service |
| BR-F15 | Every lesson occurrence must be placed before publishing. Every unplaced occurrence has null slot/room and a reason; any unplaced occurrence blocks publishing. | Service + Solver |
| BR-F16 | Soft rules are: class gaps (first priority), teacher gaps (second priority), heavy subjects early, and spreading subject hours across days. S-01/S-02 count empty periods strictly between first and last placed lesson per class/teacher per day (lunch break not modelled); S-03 uses `(periodNo - 1)` per placed heavy lesson (formula and threshold open for school confirmation, Q-02/Q-05); S-04 counts `occurrenceCount - 1` per class/subject/day with repeated occurrences. The four weights are configurable positive integers; 10/6/4/3 are provisional working defaults, not school rules (D17). | Solver + Service |
| BR-F17 | A subject is heavy for a curriculum entry when that entry's coefficient is strictly greater than the configured `heavy_subject_coefficient_threshold`. Threshold 2.5 is the provisional working value; the numeric threshold remains open for school confirmation (Q-02). | Service + Solver |
| BR-F18 | Teacher weekly limit (BR-E07/H-09) is a hard rule, not a soft score criterion. Staffing shortfalls are reported by subject and missing period count (BR-E11) before/with solving; they are never converted into a non-blocking penalty. | Solver + Service |
| BR-F19 | A solve uses the stored solve-time setting (integer 1–600 seconds, default 120), executes in the background, and returns the best feasible solution found within the budget or when stopped by the Administrator. Optimality is not guaranteed. | Solver |
| BR-F20 | Unplaced reasons use stable categories with context (TEACHER_UNAVAILABLE, DAILY_LIMIT, CLASS_SLOT_SHORTAGE, ROOM_TYPE_UNAVAILABLE, LOCKED_CONFLICT, NO_COMMON_SLOT) so the Administrator can act on them; weekly-limit staffing shortages are reported separately by subject and period count (BR-E11). | Solver + Service |
| BR-F21 | A timetable's score is saved with total score, per-criterion S-01–S-04 measures, settings/weights snapshot and calculated time. It is recomputed after every solve, refresh or manual edit. A completed or stopped run with no full placement saves the best partial score. Settings changes apply only to later solves/recalculations, never rewriting archived scores. | Service |
| BR-F22 | At most one solve run may be active per timetable. A run executes in the background, remains visible across navigation, and edit-locks the draft while Running or Stopping; edits, another solve and publish are rejected until it finishes. The Administrator may stop a running solve; stopping ends the run early and applies the best result found so far atomically as full or partial with reasons and score, then releases the lock. Results are applied atomically; failure/interruption leaves the previous draft state intact. If inputs changed before results are saved, the result is discarded as stale. | Service |
| BR-F23 | Before solving, readiness checks TS-01–TS-10 must pass. Failures block the run and list reasons with links to fix them; combinatorial feasibility (TS-11) is determined by the solver. | Service |
| BR-F24 | A draft is stale when its required occurrences or active assignments no longer match current curriculum, staffing, home rooms, room requirements or relevant settings. Stale drafts cannot be solved or published. Refresh re-syncs occurrences, preserves placements/locks that remain valid, unplaces affected occurrences with a reason and recomputes score. Published/Archived are untouched. | Service |
| BR-F25 | Manual move/place is allowed only on a Draft with no active run, only for an unlocked lesson, and only to an enabled compatible slot/room. It must satisfy BR-F08–BR-F14; an occupied target or any violation (including H-09 weekly limit) rejects the move with no change. A valid move clears the unplaced reason when applicable and refreshes score. | Service |
| BR-F26 | A lesson can be locked only when placed and only in a Draft; an unplaced lesson cannot be locked. Locked lessons are fixed for the solver and cannot be moved manually until explicitly unlocked. Derived drafts copy lock flags. | Service + Solver |
| BR-F27 | Published and Archived timetables cannot be re-solved, edited or deleted directly; only a new draft derived from a Published timetable can change future lessons. | Service |
| BR-F28 | Solver settings are a single required record; all weights and the heavy-subject threshold must be positive, the weekly hard limit must be an integer from 1 to 35 (default 16), and solve time limit must be an integer from 1 to 600 seconds (default 120). Missing or invalid settings block solving. | DB + Service |
| BR-F29 | Every schedule mutation (solve result, move, lock/unlock, refresh, publish, replacement) is atomic and version-checked. Concurrent conflicting changes return 409 and leave one consistent winning state. | Service + DB |

### 13.8 Absences

| ID | Rule | Enforcement |
|---|---|---|
| BR-G01 | An absence records enrollment, lesson occurrence, date, status JUSTIFIED or UNJUSTIFIED, optional note, recording Administrator and timestamp. | DB + Service |
| BR-G02 | The lesson must be placed in a Published or Archived timetable. The absence date must be within that timetable's effective validity (year end when valid-to is blank) and fall on the weekday of the lesson's time slot. Draft or unplaced lessons are never eligible. | Service |
| BR-G03 | The enrollment must belong to the lesson's class and academic year, and must be ACTIVE when the absence is first recorded. Previously recorded absences remain after status changes. | Service |
| BR-G04 | One absence per (enrollment, lesson, date) is allowed; duplicates return 409 and point to the existing record. Editing status/note and deleting an absence are allowed for the Administrator. | DB + Service |
| BR-G05 | Recording, editing or deleting an absence never changes timetable placements, score or solver results. No absence-rate formula or threshold exists in V1. | Service |
| BR-G06 | `recorded_by_user_id` and `recorded_at` are set by the backend from the authenticated session and server clock; clients cannot supply or alter them. | Service |

### 13.9 Input limits and validation

| Field | Limit / allowed values | Applies to |
|---|---|---|
| Academic year label | Required, max 20, unique | BR-B01 |
| Academic year dates | Both required; end > start | BR-B01 |
| Level name / order number | Name required max 20 unique; order integer ≥ 1 unique | BR-B02 |
| Stream code / name | Code required max 20 unique; name required max 100 | BR-B03 |
| Subject code / name | Code required max 20 unique; name required max 100 | BR-B03 |
| Room name / capacity / type | Name required max 50 unique; capacity integer ≥ 1; type required max 30 from list | BR-B04 |
| Class name / capacity | Name required max 50, unique in year; capacity null or positive integer | BR-D01 |
| Student names / birth date / birth place | First and last name required max 100; birth date optional; birth place optional max 100 | Service |
| Enrollment status | ACTIVE, PASSED, REPEATED, LEFT | BR-D02 |
| Teacher names / email / daily limit / weekly override | Names required max 100; email optional valid max 150 unique; daily limit null or 1–7; weekly overtime override null or 1–35 | BR-E01 |
| Curriculum coefficient / weekly hours / room type | Coefficient > 0, numeric with at most one decimal; weekly hours positive integer (Sport is 2 periods/week; totals are not padded); room type optional from list | BR-C01, D14 |
| Solver weights / weekly hard limit / heavy threshold / time limit | Weights positive integers (provisional working defaults 10/6/4/3); weekly hard limit integer 1–35 (default 16); heavy threshold positive (provisional working value 2.5); solve time limit integer 1–600 (default 120) | BR-F28, D17 |
| Timetable name / validity | Name required max 100; valid-from required; valid-to optional; both inside academic year | BR-F01, BR-F02 |
| Timetable status / enrollment status / absence status | Only the enum values defined in this document | DB |
| Absence note | Optional text; maximum length not yet confirmed (Q11) | BR-G01 |
| All API inputs | Backend validation is authoritative; frontend mirrors limits; invalid requests return field errors and change nothing. | Global |

## 14. Non-functional requirements

### 14.1 Quality requirements

Numeric targets marked **proposed** are engineering targets to confirm during the hardening phase; they are not school rules.

| ID | Area | Requirement | How it is verified |
|---|---|---|---|
| NFR-01 | Interactive performance | Under the baseline load in NFR-03 and excluding timetable solving, read/write API calls should complete with p95 ≤ 500 ms and p99 ≤ 1 s (**proposed**). | Load/performance test on a representative dataset; log slow requests. |
| NFR-02 | UI responsiveness | Initial page load should complete within about 2 seconds on a typical school network, and navigation should show feedback immediately with loading skeletons (**proposed**). | Browser performance measurement; manual checks on school hardware. |
| NFR-03 | Scale | Baseline: about 20 classes, up to 800 students, around 40–50 teachers, 35 time slots, 16 subjects and 11 streams. Design headroom: 25 classes, 1,000 students, 60 teachers and 50 rooms without architecture change (**proposed headroom**). | Seed/performance dataset at baseline and headroom; solver test instance. |
| NFR-04 | Solver time and UX | Generation obeys the configured solve-time budget (1–600 seconds, default 120), runs asynchronously in the background, exposes elapsed/running state across navigation, offers a Stop action that ends the run early and keeps the best result found so far, blocks edits for that draft and returns control promptly after completion or stop (**return within 2 seconds of solver completion or stop proposed**). | Timed solver integration tests, timeout/stop tests, UI test that navigates away, stops, and returns. |
| NFR-05 | Availability and recovery | Single-host Compose deployment; no high-availability guarantee. Database health check and restart policy; data survives restart. Daily backups plus pre-migration backup; restore drill; proposed RPO ≤ 24 h and RTO ≤ 4 h. | Restore drill; restart test; healthcheck inspection. |
| NFR-06 | Authentication security | Strong password hashing (Argon2id or bcrypt), HttpOnly/SameSite session cookie, CSRF protection on writes, secure headers, TLS at the production reverse proxy, secrets only in environment/secret storage; never log credentials or tokens. | Security checklist and integration tests for 401/403/CSRF; configuration review. |
| NFR-07 | Input and data safety | Backend validates every input; persistence uses parameterised queries/JPA; authorization is deny-by-default; student personal data is visible only to authorised Administrators; error responses do not expose stack traces or SQL. | Validation tests, authorization tests, dependency/security review. |
| NFR-08 | Auditability and immutability | Published and Archived timetables cannot be silently changed; scores retain their settings snapshot and timestamp; absences store who recorded them and when; lifecycle timestamps are preserved. | Integration tests attempting direct edits/deletes on published/archived records. |
| NFR-09 | Usability and accessibility | Target WCAG 2.1 AA for the administrator UI: keyboard operable, visible focus, labelled controls, readable contrast, errors associated with fields, no reliance on colour alone. Desktop-first with usable narrow layout. | Accessibility audit/checklist and browser checks. |
| NFR-10 | Internationalisation | All user-facing text is externalised; dates/numbers are locale-formatted; layout uses logical CSS properties; Arabic RTL will be enabled Later without schema redesign. V1 ships English only. | String extraction check; pseudo-locale/RTL smoke test before Later release. |
| NFR-11 | Maintainability and quality gates | Module boundaries from Section 3; forward-only Flyway migrations; backend integration tests with real PostgreSQL; frontend lint, format check and production build; end-to-end checks for critical journeys; migrations tested on empty and copied current databases. | CI pipeline gates; code review checklist; test reports. |
| NFR-12 | Observability | Structured logs, request/trace ID returned in errors, health endpoint for database/backend, solver run start/end/duration logged without personal data. | Log inspection; forced-error tests; health checks. |
| NFR-13 | Portability and deployment | Identical Docker Compose workflow locally and in production, with environment-specific values only. Local published ports bind to loopback; production exposes only the TLS reverse proxy. | Compose configuration tests; port binding inspection; deployment checklist. |
| NFR-14 | Browser support | Current and previous major versions of Chrome, Edge, Firefox and Safari; desktop screen 1366×768 or larger as the primary target. | Browser smoke tests on supported browsers. |
| NFR-15 | Backup and data preservation | Backups are taken before migrations and on schedule; restores are verified; database volume is never deleted or reset for upgrades; applied migrations are never edited. | Backup/restore checklist; migration review. |

### 14.2 Error handling

#### 14.2.1 Error envelope

All API errors use one JSON shape with content type `application/problem+json` (RFC 9457 style) and a stable machine-readable `code`:

```json
{
  "code": "ENROLLMENT_ACTIVE_EXISTS",
  "title": "Active enrollment already exists",
  "status": 409,
  "detail": "This student already has an active enrollment in the 2026-2027 academic year.",
  "fieldErrors": [],
  "traceId": "b7e2c1a9f3d44d6c"
}
```

Field validation errors put one entry per invalid field in `fieldErrors`, each with `field` and `message`. `detail` is safe to display to the Administrator; stack traces, SQL and internal identifiers are never returned. The `traceId` links the response to server logs.

#### 14.2.2 HTTP status usage

| Status | Use in this system | Examples |
|---|---|---|
| 200 / 201 / 202 / 204 | Success; 201 for create; 202 for accepted asynchronous solve or stop request; 204 for delete/endpoint with no body. | CRUD, start or stop solve, delete draft or enrollment. |
| 400 Bad Request | Malformed JSON, wrong type, missing required field, or field-level validation failure. | Invalid enum, level orderNo 0, overlong code, invalid email. |
| 401 Unauthorized | No session, expired session, invalid credentials. | Protected API call without cookie. |
| 403 Forbidden | Authenticated but not allowed, or missing/invalid CSRF token. | Non-admin principal, bad CSRF token. |
| 404 Not Found | Resource or endpoint does not exist. | Unknown class, timetable, student or academic year. |
| 409 Conflict | Uniqueness, capacity, reference, lifecycle, state or concurrency conflict. | Duplicate ACTIVE enrollment, class full, delete blocked, locked lesson moved, replacement start too early, published overlap, stale version, solve already running, duplicate absence. |
| 422 Unprocessable Content | Semantically unusable request that cannot start an operation though the payload is well formed. | Solve requested with missing home rooms/unstaffed subjects/settings; publish with blocking gate conditions that are not simple state conflicts. |
| 500 Internal Server Error | Unexpected backend failure; transaction rolled back; generic message and traceId. | Unhandled exception, programming error. |
| 503 Service Unavailable | Database/backend dependency unavailable or maintenance; safe retry later. | Database down during health check. |

A partial solver result is **not** an HTTP error: the solve run ends successfully and the draft carries partial completeness, unplaced reasons and score. A solver crash is a failed run (job state FAILED), not a corrupt draft.

#### 14.2.3 UI error handling

| Situation | UI behaviour |
|---|---|
| Field validation error | Keep dialog open, retain all input, highlight each field with its message, focus the first invalid field. |
| Form-level business error (400/409/422) | Keep dialog open, show a clear alert inside the dialog with the backend detail; refresh affected lists when the error indicates stale data. |
| Unauthenticated (401) | Clear client session state, redirect to Login, remember intended page; do not show a raw error page. |
| Forbidden (403) | Show an access-denied message and return to an allowed page; log the event. |
| Not found (404) on a route/resource | Show a friendly not-found state with a link back to the relevant list. |
| Delete/update blocked (409) | Keep the record, close only the spinner, show why it is blocked and the suggested alternative (for example, change status instead of removing an enrollment). |
| Unexpected server error (5xx) | Show a generic error with traceId and Retry; do not claim success; preserve unsaved form values where the browser still holds them. |
| Long-running solve | Show elapsed/running state in the background, allow navigation without losing the run, offer Stop that keeps the best result so far, show completion/stopped/failure on return; never time out the browser request silently. |
| Offline / network failure | Show a connectivity message and Retry; do not duplicate submissions (disable while pending). |

#### 14.2.4 Error handling requirements for the backend

1. Every command runs in a transaction; any exception rolls back all changes for that request.
2. Known domain exceptions map to 400/401/403/404/409/422 with stable codes; unexpected exceptions map to 500 with a generated traceId and no internal details.
3. Validation runs before state changes; optimistic version conflicts and database unique/exclusion violations are translated into 409 responses rather than 500.
4. Audit-relevant failures (failed login, solve failure, publish conflict) are logged with context but without passwords, session tokens or unnecessary student details.
5. Background solve runs always release the draft edit lock on completion, stop, failure or interruption.

## 15. Implementation roadmap

Phases are ordered by dependency. Durations are deliberately omitted until the team is staffed; sequencing and exit gates are binding.

| Phase | Scope | Depends on | Key deliverables | Exit gate |
|---|---|---|---|---|
| **P0 · Solver prototype and decision lock** | Time-boxed, throwaway Timefold prototype using fictional datasets (curriculum with Sport 2h and no padding, teachers, unavailability, rooms, enabled slots) and the rules in Section 7.3: hard rules H-01–H-09 (including the hard teacher weekly limit with per-teacher override), soft rules S-01–S-04, and subject-shortage reporting. Resolve open questions that change the domain model (weights/thresholds may remain configurable). | None | Prototype report: problem model, hard constraints working, soft-rule experiments, partial-solution reasons, staffing-shortage check, runtime benchmark within the configured 1–600 s budget (default 120 s) and background/stop semantics; updated decision log. | A full and a deliberately impossible instance both behave correctly; the team accepts the constraint model and scoring hooks before production scheduling work starts. |
| **P1 · Platform and access** | Docker Compose, PostgreSQL, Flyway baseline and forward-migration process, error envelope, health endpoint, Administrator environment seed, login/session/logout, CSRF, ADMIN guard, frontend app shell and i18n scaffold. | P0 | Running local stack; authentication integration tests; base UI shell; migration pipeline. | Unauthenticated users cannot reach any data; seeded Administrator can log in/out; tests and lint/build pass. |
| **P2 · Academic setup** | Academic years, levels, streams, subjects, rooms, time slots (enable/disable), room-type list, solver settings (four weights, global hard weekly limit default 16, heavy threshold, solve time); list/dialog pages and validation limits. | P1; P0 for settings shape | CRUD APIs and pages, seeds, validation tests, time-slot grid, settings page. | Reference data can be created and maintained; invalid limits rejected consistently; delete restrictions work. |
| **P3 · Curriculum and staffing** | Year-scoped curriculum entries with required room type (Sport 2h where present; no padding); classes with home rooms and null-aware capacity; teachers, daily limits, optional weekly overtime override, unavailability; versioned teaching assignments; class staffing, derived teacher loads and per-subject shortage diagnostics under the hard weekly limit. | P2 | Curriculum and staffing APIs/pages; Class detail Staffing tab; load and shortage calculations; readiness inputs. | Staffing coverage, teacher weeklyHours/classesCount and effective weekly limits match hand calculations for a test year; assignment/specialty constraints and H-09 overload reporting enforced. |
| **P4 · Students and enrollment** | Students page; enrollment create/status/remove; DB partial unique active enrollment and class/year FK; capacity checks; active class; class roster; enrollment history. | P2, P3 (classes) | Students page, Class detail Students tab, enrollment APIs, migration constraints, integration tests. | Active-enrollment and capacity edge cases pass, including concurrent requests; roster and activeClass always agree with stored records. |
| **P5 · Timetabling engine and workspace** | Draft creation with validity prefill, lesson occurrence generation, readiness checks, async background solve run with configurable 1–600 s budget (default 120 s) and Stop keeping best result, Timefold integration (H-01–H-09, S-01–S-04), score persistence, staffing-shortage check, partial drafts with reasons, workspace grid (class/teacher/room views), manual edits, lock/unlock, refresh stale draft. | P0, P2 (settings/time slots), P3 | Draft lifecycle APIs, solver adapter, workspace page, score panel, staffing check, unplaced panel, tests for hard/soft rules, stop/background behaviour and partial outcomes. | A full timetable and a partial draft can be generated from real setup data; manual edits enforce hard rules including H-09; locks hold across re-solve; a long run can be stopped and keeps the best result; score and reasons are saved. |
| **P6 · Publish, replace and history** | Publish gates, replacement confirmation, ending/archiving old timetables, DB exclusion constraint, read-only published/archived workspaces, “Edit as new draft”, immutable history, score snapshots. | P5 | Publish/replace APIs and UI, archive views, constraint migration, concurrency tests. | Published dates never overlap under normal and concurrent tests; replacing ends and archives the old timetable; published/archived records cannot be edited directly. |
| **P7 · Overview and absences** | Simple year-scoped Overview (counts, coverage, timetable status, readiness alerts, subject-shortage/overload alerts); absence schema/API/page for per-student per-lesson records with eligibility checks. | P4, P6 | Overview page, absence migration/API/UI, validation and counts. | Overview matches source data; absences can be recorded, edited and deleted only for eligible lessons/dates/enrollments; enrollment with absences cannot be deleted. |
| **P8 · Hardening and V1 release** | Full acceptance run (Section 16), security review, accessibility pass, performance and scale check, backup/restore drill, migration test on a copy of school data, UAT with the school, production deployment checklist. | P1–P7 | Test reports, UAT sign-off, runbook, backup evidence, release candidate. | All V1 acceptance criteria pass; no severity-1/2 defects open; rollback/restore path proven; login verified before any production exposure. |
| **L1 · Grades (Later)** | Terms, assessments, grades, grading rules and report views. | V1 release; grading rules agreed | Separate design addendum, schema migration, APIs/pages. | Not part of V1 acceptance. |
| **L2 · Teacher/student access (Later)** | Additional roles and scoped self-service views. | V1 identity extension; permission design | Role model, scoped endpoints/pages, audit. | Not part of V1 acceptance. |
| **L3 · Half groups (Later)** | Sub-class groups and group-aware lessons/constraints. | V1 timetabling model stable | Group entity/membership, solver model changes. | Not part of V1 acceptance. |
| **L4 · 4-hour lab blocks (Later)** | Multi-period lab blocks and block-aware room/teacher constraints. | L3 or an agreed block model; V1 timetable stable | Block model, solver constraints, UI. | Not part of V1 acceptance. |

**Critical path:** P0 → P1 → P2 → P3 → P5 → P6 → P7 → P8. P4 may run in parallel with P3 completion once classes exist, but P7 needs both P4 and P6. The solver prototype (P0) is intentionally early and small: it de-risks the hardest part before pages and schema are frozen.

## 16. Acceptance criteria

### 16.1 How to use these criteria

Each criterion is pass/fail and is verified through the API and, where a page is named, the browser UI. “Ref.” points to the business rules, checks or flows that define the expected behaviour. Criteria use the vocabulary of Section 1.5. Performance, security and release criteria marked **proposed** depend on the targets in Section 14.

### 16.2 Access and security

| ID | Given / when | Then | Ref. |
|---|---|---|---|
| AC-01 | A visitor with no session opens a protected page or calls a protected endpoint. | The page redirects to Login with the intended destination preserved; the API returns 401 and no data. Login and the session probe are the only public API operations. | BR-A01 |
| AC-02 | The application starts with no Administrator account and configured bootstrap values; then it starts again. | The first startup creates exactly one enabled Administrator with a hashed password and a forced password change; the second does not duplicate it or overwrite it. Login with those credentials succeeds, requires the password change, and the password is never returned or logged. | BR-A02, D01 |
| AC-03 | An authenticated Administrator logs out; later the same session cookie is used. | Logout invalidates the session and returns to Login; the old cookie receives 401. No self-registration or user-management page is reachable. | BR-A01, BR-A04 |
| AC-04 | A state-changing request is sent without a valid CSRF token, then with one. | Without it the API returns 403 and changes nothing; with a valid token and ADMIN session it succeeds. The session cookie is HttpOnly and SameSite. | BR-A04 |
| AC-05 | An authenticated principal lacking the ADMIN role calls an Administrator endpoint. | The API returns 403 and leaks no data; hiding UI controls is not the protection. | BR-A03 |
| AC-06 | The application is inspected in V1. | No Teacher or Student role, registration, login-as-teacher/student or partial role UI exists; those roles are documented as Later only. | BR-A05 |

### 16.3 Setup, curriculum and settings

| ID | Given / when | Then | Ref. |
|---|---|---|---|
| AC-07 | The Administrator creates valid academic years, levels, streams, subjects and rooms. | Records save with the limits in Section 13.9; unique keys are enforced; lists refresh. | BR-B01–BR-B04 |
| AC-08 | Invalid setup inputs are submitted: duplicate code/label/name, `orderNo = 0`, negative capacity, end date not after start date, overlong text, unknown room type. | Each is rejected with field errors, no record is saved, and existing data is unchanged. | BR-B01–BR-B04, Section 13.9 |
| AC-09 | A new database is migrated and seeded. | Exactly 35 time slots exist, Sunday–Thursday (1–5) × periods 1–7 with the confirmed times and all enabled. Slot/day uniqueness and end-after-start hold. | BR-B05 |
| AC-10 | A time slot used by a placed lesson in a Draft is disabled; then an unused slot is disabled; then an Archived-only slot is considered. | The used Draft/Published slot is blocked with 409 and the referencing timetable/lesson; the unused slot disables successfully. Archived history alone does not block disabling because Archived timetables are read-only. | BR-B06 |
| AC-11 | A room is created, referenced by a class or lesson, and deletion is attempted. | Capacity is accepted as information only; room type is validated from the list; referenced room deletion is blocked with 409 and the blocking reference. | BR-B04, BR-B07, BR-B08 |
| AC-12 | The Administrator adds curriculum entries for two academic years and different streams. | Entries are unique per year + level + stream + subject; positive coefficient and weekly hours save; optional room type saves; a duplicate tuple or non-positive value is rejected. The same subject may exist in another year or stream. | BR-C01, BR-C02 |
| AC-13 | Solver settings are missing or contain an invalid value; then valid values are saved. | Missing/invalid settings block solving with a readiness notice; valid positive weights, weekly hard limit 1–35 (default 16) and heavy threshold plus a solve time of 1–600 seconds (default 120) save as the single record. | BR-F28 |

### 16.4 People, enrollment and staffing

| ID | Given / when | Then | Ref. |
|---|---|---|---|
| AC-14 | Students are created, edited, searched and deleted. | Valid records save and appear in lists; a student with any enrollment cannot be deleted (409); one with no enrollment can be deleted. | BR-D07 |
| AC-15 | Classes are created with blank capacity, with finite capacity, and with invalid capacity. | Blank saves as null and displays “Unlimited”; finite positive capacity saves; zero, negative or non-numeric fails. Missing home room saves with a solving warning; duplicate name in the year fails. | BR-D01 |
| AC-16 | An ACTIVE enrollment is created for an eligible student in C1 for year AY1. | Roster count rises by one, the student's active class in AY1 is C1, and C1's staffing and Overview counts refresh. `academic_year_id` equals C1's year. | BR-D02, BR-D08 |
| AC-17 | A second ACTIVE enrollment for the same student in another class of AY1 is requested sequentially and concurrently; the same student is also enrolled in another year. | The same-year second ACTIVE enrollment fails with 409 or a database unique violation mapped to 409; exactly one ACTIVE enrollment remains for that student in AY1, even with concurrent requests. Enrollment in another academic year succeeds. | BR-D03, DB-03, DB-04 |
| AC-18 | A class with capacity 1 already has one ACTIVE student; a new ACTIVE enrollment and a reactivation are attempted, including concurrently. | Only one succeeds; the other receives 409. A class with null capacity never reports full and accepts eligible active enrollments. | BR-D04, BR-D09 |
| AC-19 | An ACTIVE enrollment is changed to PASSED, REPEATED or LEFT; a non-ACTIVE enrollment is changed back to ACTIVE when eligible. | The active roster, active class and seat availability update immediately. Reactivation re-checks single-active and capacity. Changing between non-ACTIVE statuses needs no capacity check. | BR-D05, BR-D08 |
| AC-20 | Removal of an enrollment with no absences is attempted; then removal of one referenced by an absence. | The unreferenced enrollment is deleted and the seat freed; the referenced one is blocked with 409 and a suggestion to change status. Student, class and year of an existing enrollment cannot be changed. | BR-D06, BR-D10 |
| AC-21 | A teacher is created with a specialty, optional daily limit, optional weekly overtime override, and then edited; a subject change is attempted while assigned. | Daily limit accepts blank (no limit) or 1–7 only; weekly override accepts blank (global limit) or 1–35 only; duplicate email is rejected; changing specialty while any active assignment exists is refused with 409. | BR-E01, BR-E03 |
| AC-22 | A teacher is assigned to a subject/class; then the teacher is changed; then teacher load and class staffing are read. | Only a teacher specialised in the subject and a subject in the class curriculum can be assigned; one ACTIVE assignment per class-subject exists. Changing the teacher ends the old version and creates a new ACTIVE version; old lessons keep the old assignment. Weekly hours, classes count, effective hard weekly limit and staffing coverage match hand calculations from ACTIVE assignments; any subject capacity shortfall is reported with its missing periods. | BR-E02, BR-E04, BR-E08–BR-E11 |

### 16.5 Timetabling, scoring and draft editing

| ID | Given / when | Then | Ref. |
|---|---|---|---|
| AC-23 | A timetable draft is created for AY1 with prefilled dates, and dates are edited within the year. | The draft opens with all required lesson occurrences for every class of AY1; count per class-subject equals curriculum weekly hours; all are unplaced initially. Valid date edits save; invalid dates are rejected. | BR-F01, BR-F02, BR-F07 |
| AC-24 | Generate is clicked while a class lacks a home room, a class-subject is unstaffed, settings are missing, a locked lesson is invalid, a teacher's assigned weekly hours exceed the effective hard limit, or a class has more weekly hours than enabled slots. | No solve starts; a blocking checklist identifies each failed TS check with a navigation link, including the short subject and missing period count when staffing is insufficient; the draft is unchanged. | TS-01–TS-10, BR-F23, BR-E11 |
| AC-25 | Generate is clicked on a ready draft, and later a running solve is stopped. | The API returns 202 and a RUNNING background run; the workspace shows elapsed/running state across navigation, and edits, another solve and publish on that draft are blocked. The solve uses the stored inputs and configured budget (1–600 s, default 120). On Stop the run ends early and the best result found so far is saved as a full or partial draft with score and reasons; natural completion also saves the best within-budget result. | BR-F19, BR-F22, NFR-04 |
| AC-26 | A full solve completes and its placements are inspected. | Every occurrence is placed; there are no class, teacher or room clashes, no disabled slot, no teacher-unavailable slot, no daily-limit breach, no teacher above the effective weekly hard limit, and every room is either matching the required room type or the class home room. Room capacity is not a constraint. | H-01–H-09, BR-F08–BR-F14, BR-E07 |
| AC-27 | A completed solve's score is inspected and the app restarted. | The score persists with total, each soft criterion S-01–S-04 and a snapshot of weights/threshold/settings; no weekly-limit warning list exists because H-09 is hard. Recalculation after a manual move matches the saved structure; settings later changed do not rewrite the saved snapshot. | BR-F17, BR-F21, BR-F28 |
| AC-28 | A solve ends with some occurrences unplaced. | The best partial placement, score and staffing diagnostics save; each unplaced occurrence has null slot/room and a reason code with context; zero unplaced is false and Publish is disabled with an explanation. | BR-F15, BR-F20, BR-E11, J4 |
| AC-29 | A solve fails/is interrupted; separately, the Administrator stops a running solve; separately, inputs change before a completed result is saved. | On failure or unexpected interruption, prior placements and score remain, the edit lock is released and the UI offers Retry. On Stop, the run ends early and the best result found so far is saved atomically as full or partial with score and unplaced reasons, the lock is released and the UI marks the run stopped. If inputs changed, the result is discarded as stale, prior state remains and the Administrator is told to refresh. | BR-F22, Figure 7.3b |
| AC-30 | An unlocked placed lesson is moved to a free compatible slot/room; separately, it is moved to a conflicting or incompatible target, including a target that would put its teacher above the effective weekly hard limit. | The valid move saves, refreshes score and persists. The invalid move is rejected with the conflicting rule (for example H-09 weekly limit), and the grid and score are unchanged. | BR-F25, H-09 |
| AC-31 | A placed lesson is locked, then a move is attempted, then Generate is run. | The direct move is refused until Unlock. Re-solving keeps the locked lesson in place while rearranging unlocked occurrences. An unplaced lesson cannot be locked. | BR-F26, D11 |
| AC-32 | Curriculum/staffing/room data changes after a draft was saved, making it stale; then Refresh is used. | Solve and Publish are blocked as stale. Refresh re-syncs occurrences with current inputs, preserves placements/locks that remain valid, unplaces affected ones with reasons, recalculates score and leaves Published/Archived untouched. | BR-F24, TS-10 |
| AC-33 | A partial draft is fixed so all occurrences are placed, and settings are changed afterwards. | The draft becomes complete and publishable after revalidation; the stored score uses the prior settings snapshot until the next solve or edit recalculates it. | BR-F21, BR-F05 |

### 16.6 Publishing, replacement and history

| ID | Given / when | Then | Ref. |
|---|---|---|---|
| AC-34 | Publish is attempted on a partial draft, a stale draft, one with a locked invalid lesson, invalid dates, or while a solve is running. | Each attempt returns 409/422 with blocking reasons and the timetable remains Draft. No Published state is entered. | BR-F05, BR-F29 |
| AC-35 | A complete, fresh, valid draft with no overlapping Published timetable is published. | It becomes Published with `published_at`; the workspace becomes read-only; blank `valid_to` is shown as “Until end of year” and treated as the academic year's end for eligibility and display. | BR-F02, BR-F04, D10 |
| AC-36 | Published P covers 2026-09-06 onward; a derived draft D has valid-from 2027-01-10 and is published with replacement confirmed. | In one transaction P.valid_to becomes 2027-01-09, P becomes Archived with `archived_at`, D becomes Published. P's lessons, score and absence history remain readable; D is in force from its start date. | BR-F06, DB-07, J5 |
| AC-37 | Replacement is attempted with valid-from equal to or before P.valid-from; separately, two overlapping publications race, or an unconfirmed overlap is published. | The too-early or unconfirmed attempt returns 409 and stays Draft. Under a race only one overlapping publication succeeds; the other rolls back with 409 from the exclusion constraint and leaves the prior Published timetable unchanged. | BR-F04, BR-F06, DB-07 |
| AC-38 | A Published or Archived timetable is edited, re-solved or deleted; then “Edit as new draft” is used on Published. | Direct mutation is rejected with no change. A separate linked Draft is created copying lessons and locks; the source remains Published and unchanged until a replacement is published. Archived timetables are permanently read-only. | BR-F03, BR-F27 |

### 16.7 Overview and absences

| ID | Given / when | Then | Ref. |
|---|---|---|---|
| AC-39 | Overview is opened for AY1 and compared with source data. | Active students, teachers, classes, staffing coverage (staffed curriculum subjects / required), current Published timetable, open drafts, validity, full/partial state, unplaced count, score summary, subject shortages under the hard weekly limit/overloaded teachers and readiness alerts match the stored records for AY1 only. Changing year updates the snapshot. | Section 5.2 P02, J2, BR-E11 |
| AC-40 | On a date covered by Published TT1, the Administrator records an absence for an ACTIVE student in TT1's class for a placed lesson whose weekday matches the date. | The absence saves with the chosen JUSTIFIED/UNJUSTIFIED status and optional note, plus server-set Administrator and timestamp. No record means “not marked absent”. | BR-G01–BR-G03, BR-G06 |
| AC-41 | Absence is attempted for a Draft or unplaced lesson, a date outside validity, a date on the wrong weekday, an inactive student, a student of another class/year, or a duplicate student/lesson/date. | Each is rejected with the specific reason and no new record; the dialog stays open or offers the existing record. | BR-G02–BR-G04 |
| AC-42 | Existing absence is edited (status/note) or deleted; then the student's enrollment is changed to LEFT and later the timetable is archived. | Edit/delete succeeds only for the Administrator and never changes placements or score. The absence remains linked after status change/archival; deletion of the enrollment is blocked while the absence exists. | BR-G04–BR-G06, BR-D06 |
| AC-43 | Absences are listed for a date after TT1 was replaced by TT2. | The list derives eligibility from the Published/Archived timetable covering that date and matching weekday, so past dates resolve to TT1's lessons and new dates to TT2's; Draft TT3 lessons never appear. | BR-G02, BR-F03 |
| AC-44 | A Published timetable with blank valid-to is replaced; absences on both sides are considered. | Dates up to the day before the replacement start resolve to the old (now Archived) timetable; dates from the new start resolve to the new Published timetable. Overview absence counts include recorded absences for the selected year without double counting. | BR-F06, BR-G02, Figure 7.4a |

### 16.8 Quality and release

| ID | Given / when | Then | Ref. |
|---|---|---|---|
| AC-45 | Invalid forms and conflicting operations are exercised in the browser. | Field errors stay inline with input preserved and focus on the first invalid field; 401 redirects to Login; 403 shows access denied; 404 shows not found; 409/422 keeps the dialog and explains the blocker; 5xx shows a generic message with trace ID and Retry. | Section 14.2.3 |
| AC-46 | The baseline and headroom datasets are loaded and normal API operations are measured; the solve is timed separately. | Proposed targets in NFR-01–NFR-04 are measured and recorded; the solve respects the configured budget (1–600 s, default 120 s), supports background execution and Stop, and returns control promptly. Results are reported before release; targets may be adjusted only by recorded decision. | NFR-01–NFR-04, BR-F19 |
| AC-47 | A backup is taken, a destructive migration rehearsal is run on a copy, and the backup is restored. | The backup restores to a working database; migrations apply forward on an empty database and on a copy of current data; applied `V1` migration checksum is unchanged and no volume reset was required. | NFR-05, NFR-15 |
| AC-48 | The production configuration is reviewed before go-live. | Only the TLS reverse proxy is publicly reachable; DB/backend are internal; secrets are outside the repository; local endpoints bind to loopback; no default or test credentials remain; authentication and CSRF are verified end to end. | NFR-06, NFR-13, BR-A04 |
| AC-49 | Automated checks and browser smoke tests run. | Backend tests pass against real PostgreSQL; lint, format check and production build pass; core journeys work on supported browsers; keyboard/focus/contrast checks pass for critical pages; no user-facing string is hard-coded outside message resources and logical layout supports a future RTL locale. | NFR-09–NFR-11, NFR-14 |
| AC-50 | V1 release readiness is assessed. | All V1 acceptance criteria above pass; no severity-1/2 defect is open; UAT is signed by the school; rollback/restore is proven; Later features (grades, teacher/student access, half groups, 4-hour lab blocks) are absent and not partly exposed. | Section 15 P8, Section 1.3 |

## 17. Open questions and assumptions

### 17.1 Decision status

The decisions in Section 1.6 are settled and are not reopened by this list. The items below are the unresolved details that still need a school or product-owner answer. Until answered, each has a **provisional working assumption** used to keep the design internally consistent. A changed answer must be recorded and reflected in the affected pages, workflows, rules, schema and tests; no numeric value, formula or school rule should be guessed in code. Questions closed by the P0-3 decision lock (Q-03, Q-04, Q-06 and Q-21) are listed separately in Section 17.3; the S-03 threshold and exact formula remain open under Q-02 and Q-05, approval metadata remains open under Q-01, timetable review remains open under Q-23 and demo seed details remain open under Q-24.

### 17.2 Open questions

| ID | Topic | Open question | Provisional assumption in this design | Decide before / impact if changed |
|---|---|---|---|---|
| Q-01 | Weekly teaching-hour limit and overtime override | D02 settles the global hard limit (default 16, configurable 1–35) and the optional per-teacher override (1–35). Remaining question: must an approved overtime override record a reason, approver or expiry date, or is a plain nullable numeric override on the teacher sufficient for V1? | A plain optional `max_hours_per_week` field on teacher master data is sufficient; there is no separate approval/expiry record or history in V1. The global default is 16; exceeding the effective limit is a hard violation (H-09), never a warning. | P2/P3 teacher and settings UI. If an approval audit trail or expiry is required, add fields/table and update BR-E01/BR-E07/H-09. |
| Q-02 | Heavy subject threshold | What coefficient value makes a subject heavy, and is the comparison `>` or `>=`? | Strictly greater than the configured positive `heavy_subject_coefficient_threshold`; **2.5** is the provisional working threshold recorded in P0-3, but the numeric value remains open for school confirmation. | P2 settings seed; P5 scoring. Changes BR-F17, S-03 and parameters. |
| Q-05 | Heavy-subject earliness | How is "early" measured and aggregated across occurrences and classes (for example by period index, morning preference, or average position)? | P0-3 retains the current prototype formula `(periodNo - 1)` per placed heavy lesson as the provisional working measure; the exact formula remains open for school confirmation. | P2/P5 scoring and score presentation. Changes BR-F16 and S-03. |
| Q-07 | Lab/special-room split | Should a subject with lab work use the lab for all weekly hours, or split hours between a normal room and a lab? | V1 applies the entry's required room type to every occurrence; no split field exists (D13). If a split is required, the curriculum model and V1 scope must be revisited. | P3/P5; data model and UI. Changes BR-C05, H-07 and lesson generation. |
| Q-08 | Official streams and curriculum | What are the final stream codes/names and the official curriculum for every academic year, level and stream (subjects, coefficients, weekly hours, room requirements) beyond the confirmed Sport 2h and no-padding rule (D14)? | The seeded stream list is provisional and all values in Section 11 are fictional placeholders. Sport is 2 periods per class per week and other subjects are never padded to a fixed total; the school supplies the remaining official values before real setup/UAT. | P2/P3 data loading and P8 UAT. Does not change code if limits hold. |
| Q-09 | Room types and inventory | What is the final room-type vocabulary, and which rooms exist for each type? Are the four schema candidates final? | Room types are a controlled application list seeded/migrated in V1; existing candidates are provisional. No separate room-type CRUD page is planned. | P2 reference setup and P5 room constraints. Changes BR-B08, P14, H-07 and TS-07. |
| Q-10 | Non-teaching days | Besides Sunday–Thursday, are there holidays, exam days or other non-teaching dates that must exclude solving and absence entry? | No holiday calendar entity exists; solving uses enabled weekly slots and absence eligibility uses timetable validity plus weekday. | P5/P7. If a calendar is required, add a V1 calendar entity, readiness/absence checks and possibly solver input. |
| Q-11 | Same-day/retroactive replacement | Must an Administrator be able to correct a timetable immediately (same valid-from as the current Published one) or backdate a replacement? If so, what should happen to already-recorded absences? | Replacement requires valid-from strictly later than the Published source's valid-from; the old one is archived and ends the day before. No retroactive rewrite. | P6 lifecycle and P7 absence history. Changes BR-F06, Section 7.3.7, DB-07 usage and UI messaging. |
| Q-12 | Disabled-slot effects | If a slot is disabled, should it be impossible to disable while any Draft uses it, or should the Administrator be allowed to force-disable and unplace affected draft lessons? Can a slot be re-enabled freely? | Disabling is blocked with 409 while any Draft or Published placed lesson uses the slot; Archived-only use does not block. Re-enabling is allowed. Draft refresh handles other changes, not forced unplacement. | P2/P5/P6. Changes BR-B06, P16 and UX for fixing blocked slots. |
| Q-13 | Expiry and “current” selection | Should a Published timetable become Archived automatically at the end of its validity, and which timetable is current on a date with no Published timetable? Are multiple sequential Published records wanted? | No automatic expiry: Published stays Published until replaced/archived; multiple non-overlapping Published records per year are allowed; on an uncovered date there is no current timetable. | P6/P7/P8 and Overview. Changes lifecycle, background job need, P02 status wording and absence eligibility. |
| Q-14 | Mid-year changes | May curriculum, staffing, room requirements or home rooms change during an active academic year? If yes, should the change affect current-year Drafts only (via refresh/derived draft), or also future-dated Published periods? | Mid-year staffing changes create a new assignment version and make Drafts stale; Published/Archived records never change. Curriculum/home-room/room changes update master data and make Drafts stale; a replacement draft is used for future periods. | P3/P5/P6. Changes BR-C03, BR-E04, BR-F24 and user guidance. |
| Q-15 | Capacity reduced below active count | If a class's finite capacity is edited below its current ACTIVE enrollment count, should the edit be blocked, warned or allowed? | Existing ACTIVE enrollments are not removed; the edit may be saved with a warning, and only new/re-activated ACTIVE enrollments are blocked until count falls below capacity. | P4 class edit. Changes BR-D01/BR-D04 and UI validation. |
| Q-16 | Absence details, correction and reporting | What maximum length applies to the note? May an Administrator edit or delete any past absence at any time, or is a correction trail needed? Is any absence-rate/statistics report required beyond the Overview counts? | Optional free-text note with no fixed maximum yet; Administrator may edit/delete; existing absences remain on status change/archive; no rate formula, threshold or report in V1. | P7 and P8. Changes schema limits, BR-G04–BR-G05, P09 and acceptance criteria. |
| Q-17 | Default academic year and empty state | Is “latest start date” the correct default year in the selector, and what should pages show when no academic year exists? | Latest `start_date` is selected when present; with no year, year-scoped pages show an empty state pointing to Setup. Ties (if ever allowed) are unresolved. | P2/P4/P5 UI. Changes default selection helper and empty states. |
| Q-18 | Authentication operations | What are the password policy, inactivity timeout, maximum session lifetime, concurrent-session allowance, account lockout and password-recovery/reset procedure for the single Administrator? | One environment-seeded Administrator (bcrypt hash); forced password change at first login; password policy 12–128 characters with uppercase, lowercase, digit, symbol, no whitespace and not containing the username; 30-minute idle session timeout; 5 consecutive failed logins lock the account for 15 minutes; explicit logout invalidates the session; no self-service reset or user-management screen. Server-side reset: `scripts/reset-admin-password.sh <username>` sets a temporary password, clears the lockout and forces a change at next login. Session lifetime and concurrent-session policy remain working defaults pending school confirmation. | P1 and P8 security review. Changes security config, login UX and operator runbook; does not change permissions model. |
| Q-19 | Non-functional numeric targets | Are the proposed p95/p99 latency, load, headroom, backup, RPO/RTO and browser targets in Section 14 acceptable to the school? | All numeric NFR targets marked **proposed** are engineering targets pending confirmation; correctness and data-safety requirements are not optional. | P8; performance/scale test plan. Adjust NFR-01–NFR-05 and AC-46 if needed. |
| Q-20 | Localisation | When will French and Arabic be needed, in which order, and should official reference data (streams, subjects, names) be stored bilingually? | V1 UI is English only with externalised strings and RTL-ready layout; users enter official names as supplied. No bilingual schema or translation workflow in V1. | Later phase; may affect master-data schema and UI strings. |
| Q-22 | Published deletion and retention | Is there any retention period after which Published/Archived timetables, score snapshots or absences may be purged? | No application deletion of Published/Archived timetables; history is retained indefinitely within the database backup lifecycle. | P6/P7 and operations. If a retention policy is required, add an authorised archival/purge design; never delete by default. |
| Q-23 | School timetable review | Have school reviewers supplied timetable review notes, corrections or sign-off for the provisional scenarios and demo data? | Review notes: **"none yet"**; school review remains open (D20). | P8 UAT; may change demo data, scenario assumptions and acceptance evidence. |
| Q-24 | Demo/seed staffing plan | Should the approved demo seed rebalancing be applied as planned (add 7 same-subject teachers AR, EN, EPS, FR, INFO, MATH, PHY; staff 11 unstaffed offerings; redistribute 67 excess periods so all teachers are at or below 16), or should approved per-teacher overrides be used instead? | Not applied; no database or seed change. The plan is approved only as a later task; the exact proposed SQL/diff must be shown and approved before any change (D19). | Later demo-data task and P8 UAT; affects staffing data and scenario evidence. |

### 17.3 Questions resolved by the P0-3 decision lock

These questions were open before P0-3 and are now settled; they are kept here so the decision trail remains explicit. Any change must be recorded in Section 1.6 and reflected in the affected rules and tests.

| ID | Topic | Resolution | Decision |
|---|---|---|---|
| Q-03 | Soft-rule weights | Four positive, configurable weights remain; **10/6/4/3** (class gaps / teacher gaps / heavy subjects / subject spread) are approved as provisional working defaults and are not school rules. Class gaps remain the intended first priority in calibration. | D17 |
| Q-04 | Gap definitions | S-01/S-02 count empty periods strictly between the first and last placed lesson of a class/teacher per day; lunch break is not modelled. | D17 |
| Q-06 | Subject spread | S-04 counts `occurrenceCount - 1` for each class/subject/day with repeated occurrences. | D17 |
| Q-21 | Solve time setting | One global setting from **1 to 600 seconds**, default **120 seconds**; solves execute in the background and can be stopped, keeping the best result found so far. This replaces the earlier 120-second cap assumption. | D09 |

### 17.4 Design assumptions

These are the working assumptions that make the design concrete. They are not additional school rules and must be revisited if an answer to Section 17.2 or 17.3 changes.

| ID | Assumption | Where it is reflected |
|---|---|---|
| AS-01 | The current code baseline is not the design target; Appendix A is the only place where current implementation is assessed. | Appendix A |
| AS-02 | A timetable draft covers all classes of its academic year and generates occurrences for every curriculum entry resolved by each class's year, level and stream. | BR-F07, 7.3.1, TS-01 |
| AS-03 | “Current Published timetable” on a date means the unique Published timetable of the year whose effective validity range covers that date; multiple non-overlapping Published records may exist. | P02, 7.3.7, Q-13 |
| AS-04 | A class's curriculum is resolved only through its academic year, level and stream; there is no per-class curriculum override in V1. | 7.3.1, 9.4, BR-C03 |
| AS-05 | Enrollment statuses are changed manually by the Administrator; V1 has no automatic year-rollover or promotion process. | BR-D05, 8.2 |
| AS-06 | Absence eligibility is determined from Published/Archived timetables (validity and weekday) and requires no separate school calendar unless Q-10 says otherwise. | BR-G02, Q-10 |
| AS-07 | Teaching assignments are versioned so historical lessons keep the teacher assignment they were built with; only ACTIVE versions affect current staffing/load. | BR-E04, BR-E08–BR-E10, DB-06 |
| AS-08 | Room types are a controlled application configuration list, not a separate Administrator-maintained entity in V1. | BR-B08, P14, Q-09 |
| AS-09 | A draft becomes stale by comparison at solve/publish time; there is no silent background rewrite of drafts when master data changes. | BR-F24, TS-10 |
| AS-10 | Later-phase tables that exist in the baseline schema (for example terms, assessments, grades) are not part of the V1 application surface and are not exposed by V1 pages or APIs. | Section 1.3, Section 9.6, Appendix A |
| AS-11 | Application timestamps are stored in UTC and displayed in a configured school time zone; calendar dates are not shifted by time-zone conversion. | Section 3.6, 9.1 |
| AS-12 | The “proposed” numeric NFRs are targets for verification, not committed service levels until confirmed under Q-19. | Section 14, AC-46 |
| AS-13 | A class's total weekly periods is the sum of its curriculum entries and is never padded to a fixed target such as 30 periods; the fictional P0-2 heavy-load scenarios use 28 periods per class with Sport 2h. | D14, Section 7.3.1, Section 11 |

## Appendix A. Current implementation versus target

### A.1 Purpose and baseline

This appendix is the **only** part of the document that describes the current code. It is a baseline assessment, not a substitute for the target design. Baseline checked on 25 December 2026: application code is `main` at `f55e578` plus the P0-3 documentation (`feature/p0-3-decision-lock`, commit `1789447`), with P1-2 backend authentication added on `feature/p1-2-auth-backend`. The P0 prototype and P0-3 decision documentation are separate from the main app.

The repository is a Spring Boot 4 / Java 21 backend, a React 19 / Vite frontend and PostgreSQL, run with Docker Compose and Flyway. The schema baseline is `V1__init.sql`, with forward migration `V2__create_app_user.sql` added by P1-2. Per the migration rule, `V1__init.sql` must not be edited; every target difference below must be delivered by new forward Flyway migrations and matching services/pages.

### A.2 Implemented in the baseline

| Area | What exists now |
|---|---|
| Platform and local stack | Local `compose.yaml` with `db`, `backend`, `frontend`; Nginx frontend proxy; backend Flyway/JPA startup; production `compose.prod.yaml` with Caddy exists as configuration but is not approved for deployment until authentication exists. |
| Database baseline | `V1__init.sql` creates academic years, levels, streams, subjects, curriculum, rooms, classes, students, enrollments, teachers, teaching assignments, timetables, time slots, lessons, teacher availability, subject room requirements, terms, assessments and grades; seeds three levels, eleven streams and 35 time slots only (no subjects, curriculum, teachers, classes or timetable rows); includes a Published-overlap exclusion constraint. Audit: no `SPORT` row or Sport=4h assumption exists in the seed; `curriculum.weekly_hours` is a generic positive integer and the seed sets no subject hours. `V2__create_app_user.sql` adds `app_user` for the single Administrator. |
| Academic setup CRUD (backend + UI) | REST CRUD and pages for academic years, levels, streams, subjects and rooms. Academic-year labels/date checks, unique codes, level `orderNo ≥ 1`, class/enrollment capacity nullable = unlimited, stream/subject length limits. |
| Students and classes | Students page and backend CRUD; Classes page with academic-year/level/stream filters, capacity-null display, home-room selection; Class detail with Overview, Students and Staffing tabs. |
| Enrollment operations | Backend list/get/create/update/delete plus frontend enroll dialog, status changes and removal. Service checks duplicate class enrollment, at most one ACTIVE per year and finite class capacity; null capacity is unlimited. |
| Teachers and staffing | Teacher page/backend CRUD with one specialty, optional daily limit 1–7, derived weekly hours/classes count for a selected or effective academic year; no configurable weekly limit/override or shortage diagnostic exists in the backend. The Staffing assign dialog warns on a hard-coded 16-hour baseline and projected-load overage (see A.3). Class Staffing lets the Administrator assign/change/remove a teacher; backend restricts a teacher to their own subject, one assignment per class-subject and a subject present in the class curriculum. |
| Curriculum | Backend CRUD and Curriculum page per level + stream with coefficient and weekly hours; total weekly hours displayed against 35; duplicate/positive validation. |
| Frontend foundation | Authenticated-shell layout is **not** present yet, but the baseline has an app shell, navigation, page header, tables, dialogs, form validation, query cache, loading/empty/error states, toast feedback and a style guide. UI strings are centralised in English. |
| Operations | Backup and restore scripts, Administrator password-reset script, environment template, local/prod Compose configuration, README runbook. |

### A.3 Partial: exists but does not yet meet the target

| Area | Baseline implementation | Gap to this design |
|---|---|---|
| Identity and access | Backend authentication is implemented: Spring Security, `app_user` (`V2__create_app_user.sql`), environment-seeded Administrator bootstrap, bcrypt password hashing, forced password change, 5-failure/15-minute lockout, server-side reset, session cookie, CSRF cookie/header, login/session/logout/change-password endpoints, deny-by-default ADMIN filter, JSON 401/403 handling, ADMIN-only Swagger, public `/actuator/health`, and authenticated backend test fixtures. The frontend still has no `/login` page, route guard, auth state or Logout control; the shell renders without authentication. | Add the frontend `/login` page P01, auth probe/state, route guard with intended destination, forced password-change screen and Logout in the authenticated shell; complete browser/API integration verification (P1-3/P1-4). Production remains blocked until this is verified. |
| Academic-year scoping | Academic years CRUD and a default “latest start date” resolver in several services. | Add a consistent top-bar year selector and propagate the selected year to all year-scoped pages; confirm empty-state behaviour (Q-17). Ensure curriculum is year-scoped. |
| Rooms and room types | Room CRUD with `room_type VARCHAR(30)` free text; capacity positive and treated as informational by current services. | Enforce a controlled room-type list, confirm values (Q-09), and apply room type in solving/editing readiness. Existing room capacity is already informational. |
| Curriculum | CRUD on `curriculum(level_id, stream_id, subject_id, coefficient, weekly_hours)`; UI compares totals with fixed 35; backend accepts any positive `weekly_hours` and has no Sport-specific constant. Audit found no Sport=4h seed or validation rule because no subject/curriculum rows are seeded at all; Sport=2 and no padding are data-setup rules (D14), not seeded constants. | Add `academic_year_id` and optional `required_room_type`; change uniqueness to include the year; filter UI by year; total should compare with enabled slots, not a fixed 35; define delete restrictions against staffing/lessons; resolve Q-07. |
| Enrollment and DB invariants | Service-level checks for active uniqueness and capacity; schema has `UNIQUE(student_id, class_id)` and no `academic_year_id`, no partial unique index. Frontend capacity fixes exist. | Add `academic_year_id` with backfill and composite FK to class/year; add DB partial unique index for one ACTIVE per student/year; map constraint violations to 409; disallow changing student/class on update; add absence-aware delete restriction and class row locking for capacity. Current service checks are not the final concurrency guarantee. |
| Teaching assignments | Table `teaching_assignments` has a hard `UNIQUE(class_id, subject_id)` and no active/version fields; changing teacher updates the row in place. Class staffing shows assignments; teacher load query works. | Add `active`, `created_at`, `ended_at`, partial unique ACTIVE per class-subject and version-on-change semantics; old lessons must keep the old assignment. Implement `F20` staleness. |
| Teacher availability | Schema has `teacher_availability(id, teacher_id, time_slot_id, available boolean)` but no API/page/solver use. | Target uses per-teacher unavailable slot rows (no row = available) exposed in Teacher detail; migrate or map the baseline table and enforce in readiness/manual edits/solver. |
| Teacher weekly limit and shortage reporting | Frontend baseline now hard-codes `WEEKLY_HOURS_LIMIT = 16` in `src/lib/constants.js` with a `>` comparison and warns when projected load `weeklyHours + assignedHours` exceeds it (`AssignTeacherDialog.jsx`; commits `9f5c989` and `1789447`), and `strings.js` says “Over the 16-hour weekly limit”. The backend still has no configurable global weekly limit, no per-teacher weekly override, no H-09 validation and no shortage diagnostic. | Remove the hard-coded frontend 16-hour assumption and source the effective limit from solver settings and any per-teacher override. Implement the global configurable hard limit (default 16, 1–35) in `solver_settings`, optional per-teacher `max_hours_per_week` override (1–35), hard H-09 enforcement in solver/readiness/manual edits/publish, and per-subject shortage reporting (subject + missing periods) in readiness/overview/workspace. The 16-hour default is a settled design default (D02), not a substitute for the configurable limit. |
| Error handling | `GlobalExceptionHandler` returns Spring `ProblemDetail` for 400/404/409/500 with an `errors` list for bean validation and generic 409 for integrity violations. | Align to the Section 14.2 envelope: stable `code`, `fieldErrors`, `traceId`, explicit 403/422/503 mapping and safe details; ensure UI maps these consistently. Current error bodies are close in spirit but not the target contract. |
| Overview | `/` page is a placeholder with no backend aggregation. | Implement the year-scoped overview endpoint and cards/alerts/links described in P02, sourcing timetable status, coverage, subject-shortage/H-09 overload alerts and readiness. |
| Teacher/student UI | Teachers page lists CRUD and loads; no unavailability grid. Students page lacks year/status/active-class filters and enrollment-history drawer in the target form. | Add target elements on P03/P04; keep enrollment mutations on Class detail as designed. |
| Internationalisation | English strings are centralised in a frontend strings module. | Add message resource extraction/keys and RTL-ready logical layout; French/Arabic translations are Later (NFR-10, Q-20). |
| Baseline schema ahead of UI | `timetables`, `time_slots`, `lessons`, `terms`, `assessments`, `grades`, `subject_room_requirements` exist in `V1__init.sql` but have no services/endpoints/pages. | Do not expose or rely on them as implemented. Evolving scheduling tables requires forward migrations; grades/terms/assessments remain Later and out of V1 UI. |

### A.4 Missing: target capabilities not implemented

| Capability | Target reference | What must be built |
|---|---|---|
| Frontend login and route guard | Section 4, P01, BR-A01–BR-A05, J1 | Backend security, `app_user`, bootstrap, password encoder, session/CSRF, auth endpoints/probe and backend tests are present (P1-2). Still to build: frontend `/login` page P01, auth state/probe, route guard with intended destination, forced password-change screen, authenticated-shell Logout and end-to-end P1-4 checks. |
| Time-slot management | P16, BR-B05–BR-B06 | `time_slots.enabled`, slot list/update API, Sunday–Thursday × 7 grid UI, enable/disable restrictions, seed migration alignment. |
| Solver settings | P17, BR-F28, Q-01–Q-03, Q-05, Q-21 | Singleton `solver_settings` with four provisional configurable weights, global hard weekly limit (default 16, 1–35), heavy threshold and solve time 1–600 (default 120); validation, read/update endpoint and page; readiness failure when absent. |
| Teacher weekly override and shortage reporting | P04, P06d, P08, P02, BR-E07, BR-E11, D02 | Optional per-teacher `max_hours_per_week` override (1–35), effective weekly limit display, H-09 overload markers and per-subject shortage reporting (subject + missing periods) across readiness/overview/workspace. |
| Teacher unavailability | P04, BR-E05 | API/page grid to mark unavailable slots, using target availability semantics. |
| Timetable lifecycle API and workspace | P07-P08, Section 7.3, BR-F01-BR-F29 | Draft create/list/detail/update/delete, validity defaults, occurrence generation, state/version fields, lineage; workspace page with By class/By teacher/By room grid, lesson cards, unplaced panel, score panel, staffing check and teacher weekly-load panel, Publish/Edit-as-new-draft actions. |
| Timefold solver and readiness | 7.3.1–7.3.5, BR-F08–BR-F23, BR-E07, BR-E11 | Timefold dependency/adapter, problem snapshot, hard constraints H-01–H-09 (including the teacher weekly hard limit with per-teacher override), soft rules S-01–S-04 with four provisional configurable weights, subject-shortage reporting, readiness checks TS-01–TS-10, async background run tracking with configurable 1–600 s budget (default 120 s) and Stop keeping the best result, partial result with reasons, score persistence and settings snapshot. |
| Manual edits, locks and refresh | 7.3.6, BR-F24–BR-F26 | Move/place/unplace validation, lock/unlock, stale detection and refresh, optimistic concurrency, score recalculation. |
| Publish, replace, archive | 7.3.7, Section 8.1, BR-F03–BR-F06 | Publish gate service/API/UI, confirmation, transaction ending/archiving old timetable, derived draft flow, DB exclusion usage, archive browsing, read-only enforcement. |
| Timetable score persistence | 9.2, BR-F21 | `timetable_score` entity/migration and write/read integration with solve/manual edits. |
| Absence management | P09, 7.4, BR-G01–BR-G06 | `absence` entity/migration, eligibility queries over Published/Archived lessons, duplicate protection, create/edit/delete API/page, audit fields, absence-aware enrollment deletion, Overview counts. |
| Overview backend and page | P02, J2, AC-39 | Year-scoped aggregate service/endpoint and real Overview page replacing the placeholder. |
| Later features | Section 1.3, Section 9.6 | Grades/terms/assessments UI and rules; Teacher and Student access; half groups; 4-hour lab blocks. The baseline tables for terms/assessments/grades are not a V1 feature. |

### A.5 Baseline schema-to-target delta

This list is a migration checklist, **not** SQL to run. Every change requires its own reviewed forward migration and data backfill where current rows exist.

| Baseline object | Target change |
|---|---|
| `app_user` | Added by `V2__create_app_user.sql`: unique username, bcrypt password hash, ADMIN role, enabled flag, `must_change_password`, `failed_login_attempts`, nullable `locked_until` and `password_changed_at`, `created_at`; seeded from environment only while the table is empty. |
| `curriculum` | Add `academic_year_id` and nullable `required_room_type`; replace unique `(level_id, stream_id, subject_id)` with `(academic_year_id, level_id, stream_id, subject_id)`; backfill year before making non-null. |
| `classes` | Add unique `(id, academic_year_id)` to support enrollment's composite foreign key; preserve existing year/name uniqueness. |
| `enrollments` | Add `academic_year_id`, backfill from class, make non-null, add composite FK to class/year and partial unique index on `(student_id, academic_year_id) WHERE status = 'active'`; check existing data for duplicates before creating the index and resolve through a reviewed data-fix plan. |
| `teachers` | Add nullable `max_hours_per_week` (SMALLINT) with CHECK 1–35 when present for the approved per-teacher weekly overtime override; preserve `max_hours_per_day`. |
| `teaching_assignments` | Add `active`, `created_at`, `ended_at`; replace unconditional unique with partial unique active per class/subject; backfill current rows active and handle existing lessons. |
| `time_slots` | Add `enabled BOOLEAN NOT NULL DEFAULT TRUE`. |
| `teacher_availability` | Target is `teacher_unavailability(teacher_id, time_slot_id)` with composite PK; migrate meaningful rows (unavailable rows) and retire/stop using the boolean shape through a reviewed migration, preserving existing data. |
| `timetables` | Add `derived_from_id` self-FK, `published_at`, `archived_at`, `version`; keep the `no_overlapping_published` exclusion constraint. Validate/backfill status-related timestamps. |
| `lessons` | Add `unplaced_reason`; add placement/lock/reason CHECKs; use partial unique index on `(timetable_id, time_slot_id, room_id)` for placed rows; keep cascade delete only from Draft timetables. |
| `timetable_score` | New one-to-one table keyed by `timetable_id` with total, criteria/settings snapshot JSON and calculated timestamp; no weekly-warning payload because H-09 is hard. |
| `solver_settings` | New singleton table with four weights, global hard weekly limit (`weekly_hours_limit`, default 16, 1–35), heavy-coefficient threshold, solve time 1–600 (default 120) and updated timestamp. |
| `absence` | New table with enrollment, lesson, date, status, note, recording user and timestamp; unique enrollment/lesson/date; FK restrictions. |
| seed data (`V1__init.sql`) | No subject, curriculum, teacher or Sport rows are seeded and `V1__init.sql` must not be edited. Sport=2 (no padding) and fictional teacher capacity are setup/scenario data. P0-3 approved a later demo-rebalancing task only (add 7 same-subject teachers, staff 11 unstaffed offerings, redistribute 67 excess periods so all teachers are at or below 16; approved overrides are an alternative); no seed change is made now, and the exact proposed SQL/diff must be shown and approved before any change (D19, Q-24). |
| `terms`, `assessments`, `grades`, `subject_room_requirements` | Present in baseline but not part of the V1 target ERD. Leave untouched unless a reviewed migration repurposes them; grades remain Later. `subject_room_requirements` is superseded by `curriculum_entry.required_room_type` in the target. |

### A.6 Summary

The baseline is a solid CRUD foundation for academic setup, students, classes, enrollment logic, teachers and staffing, with a React shell and Docker/Flyway plumbing. It does **not** yet contain the V1 differentiators: authentication, time-slot configuration, solver settings, Timefold scheduling, timetable lifecycle, scoring, publishing, Overview data or absences. The read-only Sport=4h/weekly-limit audit found **no** Sport=4h assumption in database seed or backend data (no subjects/curriculum are seeded and no `SPORT` reference exists); the frontend now hard-codes the 16-hour default with a projected-load warning (commits `9f5c989`, `1789447`) but has no configurable/effective limit, and the backend has no weekly-limit or shortage implementation. The P0 solver prototype and P0-3 decision lock are complete in the throwaway prototype and documentation; production scheduling, the forward migrations that make enrollment and scheduling invariants enforced, and authentication remain the highest-risk early work.

