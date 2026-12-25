# P0-2 evidence and P0-3 decision lock report

Date: 2026-12-25
Branch: `feature/p0-3-decision-lock` (P0-2 evidence plus P0-3 decision lock; P0-2 prototype work was on `feature/p0-2-html-export`)
Status: **P0 complete** - P0-2 experimental rules implemented and tested; **P0-3 decision lock done** and the P0 exit gate accepted.

This report carries the P0-2 evidence and records the P0-3 decision lock
(Section 10). The P0-2 measurements below remain experimental prototype
evidence; P0-3 accepted the constraint model and scoring hooks as recorded in
`docs/design.md` Section 1.6 (D01-D21) and Section 17. The teacher weekly limit
is a hard rule (H-09, default 16, configurable 1-35, optional per-teacher
overtime override); Sport is 2 periods per class per week without padding;
solve time now defaults to 120 s, configurable 1-600 s, runs in the background
and can be stopped while keeping the best result so far. Soft weights remain
provisional and configurable; the S-03 threshold (2.5) and exact formula remain
open for school confirmation.

Nothing in `backend/`, the database, `V1__init.sql` or compose files was
changed by P0-2 or P0-3. The only related main-app change is the separately
committed frontend weekly-limit/projected-load warning fix (`9f5c989`,
`1789447`); P0-3 itself changed documentation only (including regenerated
`docs/design.pdf`).

## 1. Scope delivered

- Experimental Timefold implementation of hard rules H-01..H-09 and soft rules
  S-01..S-04, with four soft weights, the global hard weekly limit (default 16,
  range 1-35) and per-teacher optional weekly override read from
  `SolverSettings`/`Teacher`.
- Independent post-solve hard-rule validation (`HardRuleValidator`) and
  independent score/measure evaluation (`ScoreEvaluator`), each duplicating the
  rule logic without reading Timefold's score.
- `StaffingShortageAnalyzer`, which reports per subject the required periods,
  effective teacher capacity, teachers over limit and shortfall periods when
  staffing cannot satisfy H-09; console and HTML output include this check.
- Deterministic partial-solution analysis (`UnplacedReasonAnalyzer`) using the
  six stable design categories.
- Fictional datasets: 2-class baseline (20 lessons, no SPORT), 4-class heavy
  load (112 lessons, 28 per class, 11 teachers) and 20-class heavy load (560
  lessons, 28 per class, 38 teachers), all with Sport 2h and no padding; plus a
  deliberately impossible daily-limit scenario.
- Weight-experiment and single-solve benchmark harness (first initialized /
  hard-valid / complete times and checkpoint scores), multi-seed support, and a
  Timefold 2.9.0 / Spring Boot 4.2.0 compatibility check.
- Self-contained HTML report export with staffing check, teacher weekly load,
  soft-measure details and class/teacher grids.
- P0-3 decision lock: approved model/scoring/UX decisions recorded in
  `docs/design.md` (D15-D21), resolved questions Q-03/Q-04/Q-06/Q-21 moved to
  Section 17.3, remaining open items Q-01/Q-02/Q-05/Q-23/Q-24 recorded, and the
  S-03 heavy-subject comparison evidence summarized in Section 10.
- 66 automated tests, all passing (no prototype code changed for P0-3).

## 2. Versions and toolchain

| Item | Version |
|---|---|
| Java runtime used | Oracle JDK 25 LTS (25+37-LTS-3491) |
| Java compile target | 21 (`maven.compiler.release=21`) |
| Maven | 3.9.12 |
| Timefold Solver | 2.9.0 (`timefold-solver-core`; latest stable; `2.10.0-rc-1` is a pre-release) |
| Jackson databind | 2.23.1 |
| JUnit Jupiter | 5.14.5 |
| SLF4J Simple | 2.0.20 |
| Machine | AMD Ryzen 7 3700U, 4 cores / 8 logical processors; Timefold single-threaded |

## 3. Model decisions made in P0-2

1. **Atomic placement.** P0-1 had two separate planning variables (`timeSlot`,
   `room`). During P0-2 development that caused the solver to get stuck with
   partially placed lessons because construction/local search had to move both
   variables separately. The model now has one planning variable,
   `Placement(TimeSlot, Room)`, whose value range is every complete pair of
   enabled slot and room. `Lesson.getTimeSlot()` and `getRoom()` are derived
   views; `isPlaced()` is true only when both are set. `Placement` still permits
   null components so tests and the independent validator can represent H-01
   inconsistent states; the solver itself only chooses complete placements or
   `null`.
2. **Locks.** `Lesson.isLocked()` is a Timefold `@PlanningPin`. A locked lesson
   is pinned to its placement. P0-2 only tests pinning; readiness check TS-08
   (invalid locks block solving) belongs to P5.
3. **Completeness score level.** Hard violations occupy `hard`; an unplaced or
   partially placed lesson costs `-1medium` so the solver maximises
   completeness before soft preferences; weighted S-01..S-04 penalties occupy
   `soft`. The teacher weekly limit is now hard H-09, not a soft warning. The
   publish completeness gate is H-10 in `docs/design.md`, not a solver
   constraint.
4. **Settings as a problem fact.** `TimetableSolution.solverSettings` is exposed
   as a singleton problem-fact collection (`getSolverSettingsList()`) so soft
   constraints can `join(SolverSettings.class)` and read overridden weights.
   `SolverSettings` holds four positive weights, `weeklyHoursLimit` (hard global
   limit, default 16, range 1-35), the heavy threshold and solve time;
   `effectiveWeeklyLimit(Teacher)` returns the teacher's `weeklyMaxHours`
   override when set, otherwise the global limit. `weeklyWarningWeight` was
   removed.
5. **`forEachIncludingUnassigned`.** Confirmed in P0-2: Timefold 2.9.0's plain
   `forEach(Lesson.class)` skips unplaced/partially placed lessons during
   construction. H-01, H-05, H-06, H-09 and the medium completeness constraint
   use `forEachIncludingUnassigned(Lesson.class)`.
6. **Hard penalty units.** Every hard violation unit costs one hard unit in both
   `TimetableConstraintProvider` and `HardRuleValidator`: H-01/H-05/H-06/H-07 =
   1 per violating lesson, clashes = `count - 1`, H-08 = `count - dailyMax`,
   H-09 = `count - effectiveWeeklyLimit`. Duplicate unavailability rows cannot
   stack H-06 because the loader rejects duplicate teacher/slot rows and
   Timefold rejects duplicate facts.
7. **Sport 2h and teacher capacity.** Fictional 4-class and 20-class scenarios
   use 7 subjects including SPORT at 2 periods/class/week, giving 28 periods per
   class (112 and 560 lessons) with no padding to 30. Enough fictional teachers
   are added so every subject fits the 16-period hard weekly limit; when
   staffing is reduced (e.g. `--weekly-limit 8`), the shortage analyzer reports
   each subject and missing periods.

## 4. Rules as implemented (experimental)

### Hard rules H-01..H-09

| ID | Timefold constraint | Independent validator | Penalty unit |
|---|---|---|---|
| H-01 | partially placed lesson | `isPartiallyPlaced()` | 1 |
| H-02 | class/slot count > 1 | class/slot grouping | `count - 1` |
| H-03 | teacher/slot count > 1 | teacher/slot grouping | `count - 1` |
| H-04 | room/slot count > 1 | room/slot grouping | `count - 1` |
| H-05 | assigned slot disabled | assigned slot disabled (also partial) | 1 |
| H-06 | teacher unavailable at slot | set lookup of unavailability rows | 1 |
| H-07 | room type mismatch or non-home room | same rule incl. class home room | 1 |
| H-08 | teacher/day count > daily limit | same rule; null limit skipped | `count - dailyMax` |
| H-09 | teacher/week count > effective weekly limit | same rule; per-teacher override else global; strictly above only | `count - effectiveWeeklyLimit` |

### Soft rules S-01..S-04 (provisional measures, accepted by P0-3)

| ID | Measure used in P0-2 | Weight (baseline fictional) |
|---|---|---|
| S-01 | empty periods strictly between first and last placed lesson of a class in one day | `classGapWeight = 10` |
| S-02 | same gap count per teacher per day | `teacherGapWeight = 6` |
| S-03 | `(periodNo - 1)` for each placed lesson whose coefficient is strictly greater than threshold (threshold 2.5) | `heavySubjectWeight = 4` |
| S-04 | `occurrenceCount - 1` for each class/subject/day with repeated occurrences | `subjectSpreadWeight = 3` |

Lunch break is not modelled; gaps count all empty periods between first and
last lesson. H-09 counts **placed** periods per teacher across the week; the
staffing shortage check compares required subject periods with effective
teacher capacity on current assignments.

P0-3 accepted the S-01/S-02 gap measure, the S-04 repeated-occurrence measure
(`occurrenceCount - 1`) and the four positive configurable weights with
working defaults 10/6/4/3 as provisional (not school rules). The current S-03
measure `(periodNo - 1)` per placed heavy lesson is retained provisionally, but
threshold 2.5 and the exact formula remain open for school confirmation
(Q-02, Q-05). The H-09 rule, default 16 and range 1-35 are settled; only
optional override approval metadata remains open under Q-01.

## 5. Test results

Command: `mvn -f prototype/solver-p0/pom.xml test`

Result: **BUILD SUCCESS - 66 tests run, 0 failures, 0 errors, 0 skipped**
(~55 s, dominated by the 20 s 20-class integration test).

| Test class | Tests | Coverage |
|---|---|---|
| `DatasetLoaderTest` | 20 | P0-1 loader cases, weekly hard-limit default/range/override and Sport fixture assumptions |
| `HardRuleValidatorTest` | 13 | H-01 partial placements; H-02..H-07 clashes/slots/unavailability/room rules; H-08 daily excess; H-09 weekly excess, override and strict boundary |
| `StaffingShortageAnalyzerTest` | 4 | Sufficient staffing, per-subject shortfall, overload counting and shortage messages |
| `ScoreEvaluatorTest` | 6 | Known-gap soft measures, strict heavy threshold (2.5 is not heavy), hard H-02/H-08/H-09 parity, weight override parity with Timefold |
| `UnplacedReasonAnalyzerTest` | 8 | `ROOM_TYPE_UNAVAILABLE` (none and all-occupied), `LOCKED_CONFLICT`, `DAILY_LIMIT`, `TEACHER_UNAVAILABLE`, `CLASS_SLOT_SHORTAGE`, `NO_COMMON_SLOT`, still-placeable fallback, determinism/sorting |
| `SmokeSolveTest` | 3 | 2-class solve complete with real soft score, grids, version resolution |
| `P02SolveIntegrationTest` | 7 | 2-class, 4-class and 20-class feasibility/structure/parity; impossible scenario across seeds 1 and 2; valid lock pinned; invalid lock kept and reported by independent validator; benchmark checkpoints monotonic and captured |
| `HtmlReportExporterTest` | 5 | Summary totals, staffing/load sections, 20 class + 38 teacher grids, escaping and HTML file writing |

Independent-vs-Timefold score parity is asserted throughout: on solved
scenarios the independent `ScoreEvaluator` matched Timefold's score exactly
(printed as `MATCH` by the CLI), and `HardRuleValidator` revalidated every final
placement H-01..H-09 without reading the Timefold score.

## 6. Scenario results

### 6.1 Deliberately impossible scenario (`impossible-daily-limit`)

Fictional setup: `T-MATH-1` teaches 8 MATH periods (4 in each of `C1`/`C2`),
daily limit 1, 5 teaching days, so at most 5 MATH periods can be placed. Both
tested seeds reach `0hard/-3medium/-4soft`, 17/20 placed, hard rules PASS, and
all three unplaced lessons report `DAILY_LIMIT` with the same context and no
slot/room. Reasons are sorted by lesson id and identical across repeated
analyses. The solver never trades an H-08 violation for placing a lesson. A 5 s
CLI run produced:

```text
Timefold score: 0hard/-3medium/-4soft
Independent evaluator score: 0hard/-3medium/-4soft (MATCH)
Measured wall time: 5293 ms
Placed (slot + room): 17 / 20; not fully placed: 3
Independent hard rules H-01..H-09: PASS; complete: no
Soft measures: classGaps=0, teacherGaps=0, heavyEarliness=1, subjectSpreadRepeats=0
Weighted soft penalties: classGaps=0, teacherGaps=0, heavySubject=4, subjectSpread=0, total=4
  UNPLACED C2-MATH-2 [DAILY_LIMIT] teacher=T-MATH-1, enabledSlots=34, teacherUnavailableEnabledSlots=2, teacherDailyMax=1, teacherDaysAtDailyLimit=5, homeRoom=HR2, lockedPlacedLessons=0, classPlacedLessons=7, teacherPlacedLessons=5
  UNPLACED C2-MATH-3 [DAILY_LIMIT] ... (same context)
  UNPLACED C2-MATH-4 [DAILY_LIMIT] ... (same context)
```

### 6.2 4-class benchmark (112 lessons)

Command (seed 1): `--scenario four-class --benchmark --seconds 5 --seed 1 --checkpoints 1,3,5 --no-grid`

- Scenario: 4 classes x 28 periods (Sport 2h, no padding), 11 shared teachers
  all within the 16-period hard weekly limit, staffing check sufficient.
- First initialized solution: **25 ms**; first hard-valid (`hard=0`): **25 ms**;
  first complete (`hard=0, medium=0`): **1,385 ms**.
- Checkpoints: 1 s `0hard/-112medium/0soft` (observed 25 ms, 0 placed); 3 s
  `0hard/0medium/-247soft` (observed 2,142 ms, 112 placed); 5 s
  `0hard/0medium/-243soft` (observed 4,871 ms, 112 placed).
- Final: 112/112 placed, independent hard rules H-01..H-09 PASS, evaluator
  MATCH. Measures: classGaps 2, teacherGaps 2, heavyEarliness 40,
  subjectSpreadRepeats 17; weighted penalties 20 / 12 / 160 / 51 = 243. No H-09
  violation and no staffing shortage.
- The 4-class scenario is feasible well inside the 120 s target (complete in
  under 1.5 s on this machine).

### 6.3 20-class 2-minute solve and HTML report (560 lessons)

Command (seed 1):
`--scenario twenty-class --seconds 120 --seed 1 --no-grid --html prototype/solver-p0/reports/twenty-class-120s-seed-1.html`

- Scenario: 20 classes x 28 periods (Sport 2h, no padding), 7 subjects, 38
  shared teachers staffed within the 16-period hard weekly limit, 3 labs, 3
  computer rooms, 20 home rooms, 34 enabled slots.
- Timefold score: `0hard/0medium/-1694soft`; independent evaluator:
  `0hard/0medium/-1694soft` (MATCH); measured wall time 120,271 ms.
- Placed: **560 / 560**; unplaced: 0; independent hard rules H-01..H-09 PASS;
  staffing check sufficient for every subject; no teacher over the effective
  weekly limit.
- Soft measures: classGaps 5, teacherGaps 32, heavyEarliness 285,
  subjectSpreadRepeats 104. Weighted penalties: classGap 50, teacherGap 192,
  heavySubject 1,140, subjectSpread 312, total 1,694.
- Exported HTML artifact: `reports/twenty-class-120s-seed-1.html` (self-contained,
  58 grid tables = 20 classes + 38 teachers), containing run summary, soft
  score summary, H-09 staffing check, teacher weekly load, S-01..S-04 details,
  and class/teacher weekly grids.

### 6.4 Superseded benchmark evidence

Earlier P0-2 runs used 30 periods/class and 600 lessons (4-class 120 lessons,
20-class 600 lessons with 30 teachers) and treated a weekly over-limit teacher
as a soft warning (S-05). Those results (including the 10-minute multi-seed
benchmark and 5-weight experiments) are **superseded** by the Sport=2,
28-period scenarios and hard H-09; they are not comparable to Section 6.2/6.3
and were not carried forward as evidence for the current rules. The benchmark
harness still supports `--benchmark` up to 600 s and `--weights` with four
weights for prototype experiments; the P0-3 heavy-subject comparison outcome
is recorded in Section 10.2.

## 7. Timefold 2.9.0 vs Spring Boot 4.2.0 / Java 21 compatibility

Finding: **compatible at the build/dependency level**. The backend itself was
not modified; P0-2 stays inside `prototype/solver-p0/`. In addition to the POM
inspection below, a throwaway project outside the repository under
`%TEMP%\timefold-sb-compat` (Spring Boot parent 4.2.0, `java.version=21`,
dependency `timefold-solver-spring-boot-starter:2.9.0`) resolved and compiled a
class using `SolverConfig`, `SolverFactory` and `@SpringBootApplication`
successfully (`mvn compile`, exit 0). Its dependency tree resolved
`spring-core 7.1.0`, `spring-boot-starter 4.2.0`, `spring-boot-persistence
4.2.0`, `spring-boot-autoconfigure 4.2.0`, `timefold-solver-core 2.9.0`,
`timefold-solver-jackson 2.9.0` and `tools.jackson.core:jackson-databind 3.1.8`
(Jackson 3 managed by Spring Boot 4.2.0). This is a compile/dependency check,
not a Spring context run or backend integration test.

Evidence from Maven Central POMs (fetched 2026-12-24):

| Artifact | Fact |
|---|---|
| `timefold-solver-build-parent:2.9.0` | `<version.org.springframework.boot>4.2.0</version.org.springframework.boot>`; `<maven.compiler.release>21</maven.compiler.release>` |
| `timefold-solver-spring-integration:2.9.0` | imports `tools.jackson:jackson-bom:3.3.0` before `spring-boot-dependencies:4.2.0` |
| `timefold-solver-spring-boot-starter:2.9.0` | depends on `org.springframework.boot:spring-boot-starter`, `spring-boot-persistence` (Spring Boot 4 modular artifact), and Jackson 3 (`tools.jackson.core:jackson-databind`, optional in autoconfigure) |
| `spring-boot-starter-parent:4.2.0` / `spring-boot-dependencies:4.2.0` | Spring Framework 7.1.0, Jackson 3.1.8 managed, Java baseline 17 (Java 21 supported), manages `spring-boot-persistence` |
| `backend/pom.xml` | parent `spring-boot-starter-parent:4.2.0`, `java.version=21` - matches Timefold 2.9.0's build baseline exactly |

Caveats for P5 integration (not blockers):

1. If the backend imports `timefold-solver-bom:2.9.0`, Timefold's Spring
   integration POM imports Jackson 3.3.0 **before** Spring Boot 4.2.0's managed
   Jackson 3.1.8; order matters if Spring Boot BOM import is also present.
   Timefold's own comment says Jackson 3.3.0 must be brought in sync and
   imported first. The backend should either follow Timefold's starter
   dependency setup (or pin Jackson 3.3.0 consistently) and run a Spring context
   smoke test in P5.
2. The backend currently has no Timefold dependency. Adding
   `timefold-solver-spring-boot-starter:2.9.0` is a P5 task, not P0-2.
3. The prototype uses plain `timefold-solver-core:2.9.0` with Jackson 2.23.1
   and does not exercise Spring Boot autoconfiguration.

## 8. P0-2 design differences and their P0-3 dispositions

1. **Atomic `Placement` planning variable.** Accepted in P0-3 (D15): one
   planning variable `Placement(time_slot, room)` with both values set together
   or both null. Locks are `@PlanningPin`; invalid locked placements are caught
   by TS-08 readiness in P5.
2. **Medium completeness level.** Accepted in P0-3 (D16): `-1` per unplaced or
   partially placed lesson after hard violations and before soft penalties.
   Publish completeness remains the separate H-10 gate.
3. **Soft formulas and weights.** Resolved in P0-3 (D17):
   - S-01/S-02 count empty periods strictly between the first and last placed
     lesson per class/teacher per day; lunch break is not modelled.
   - S-03 keeps the current prototype formula `(periodNo - 1)` per placed heavy
     lesson; threshold 2.5 and the exact formula remain **open for school
     confirmation** (Q-02, Q-05).
   - S-04 counts `occurrenceCount - 1` per class/subject/day with repeated
     occurrences.
   - The four positive weights are configurable; 10/6/4/3 are provisional
     working defaults, not school rules. The `solver_settings` shape is locked
     for P2: four weights, weekly hard limit 1-35 (default 16), positive heavy
     threshold, solve time 1-600 s (default 120 s).
4. **Hard weekly limit and shortage reporting.** Approved in P0-3: pre-solve
   capacity/shortage reporting (TS-06, BR-E11) plus the projected-load
   assignment warning; demo seed rebalancing is deferred and no DB change is
   made now (D19, Q-24). H-09 is enforced on placed periods; the global limit
   (default 16, range 1-35) and optional per-teacher override are settled.
   Whether an approved override records a reason, approver or expiry remains
   open (Q-01).
5. **Unplaced reason analyzer is a heuristic.** Approved in P0-3 (D18): six
   stable categories (`TEACHER_UNAVAILABLE`, `DAILY_LIMIT`,
   `CLASS_SLOT_SHORTAGE`, `ROOM_TYPE_UNAVAILABLE`, `LOCKED_CONFLICT`,
   `NO_COMMON_SLOT`) with context and deterministic sorting. The counterfactual
   relaxation order is documented as a heuristic, not a proof of infeasibility;
   `NO_COMMON_SLOT` remains the search-quality fallback.
6. **Invalid locked placement.** Accepted in P0-3: `@PlanningPin` locks remain;
   P5 implements TS-08 readiness that blocks invalid locks before solving.
7. **Solve time and long runs.** Resolved in P0-3 (D09): production solves
   default to 120 seconds, configurable 1-600 seconds, run in the background
   across navigation and can be stopped while keeping the best result found so
   far. This replaces the earlier 120-second cap/assumption in Q-21 and related
   rules, UI descriptions, sequence diagrams and acceptance criteria. The
   throwaway CLI was not changed: its normal solve remains capped at 120 s and
   `--benchmark` supports up to 600 s.
8. **Spring Boot starter integration.** Accepted in P0-3 (D21): Timefold Solver
   2.9.0 against Spring Boot 4.2.0 / Java 21; the Jackson BOM ordering and
   Spring context smoke test remain a P5 backend task when the dependency is
   added.
9. **Read-only main-app audit and weekly-limit warning.** `V1__init.sql` seeds
   only levels, streams and 35 time slots (no subjects/curriculum/teachers/
   SPORT), and the backend has no weekly-limit or shortage implementation. The
   frontend now hard-codes `WEEKLY_HOURS_LIMIT = 16` with a `>` comparison and
   warns when projected load `weeklyHours + assignedHours` exceeds 16
   (`AssignTeacherDialog.jsx`, strings; commits `9f5c989`, `1789447`). The
   remaining target work is to source the effective limit from settings and
   per-teacher overrides in P2-P5. No DB/seed edits were made; the approved demo
   seed plan is recorded in Section 10.4 and needs exact SQL/diff approval first.

## 9. Next step

**P0 is complete.** The next global roadmap task is **`P1-2`** - Authentication
backend (deployment blocker): `app_user` via the first forward Flyway
migration, environment-seeded Administrator, password hashing, session cookie,
CSRF, login/session/logout endpoints and deny-by-default ADMIN filter. `P1-3`
(login page/guard/shell) and `P1-4` (authentication integration tests) follow
and all three must be Done before any deployment or production exposure.
Approved demo-seed details and school-confirmation items (Q-01, Q-02, Q-05,
Q-23, Q-24) remain follow-ups; they do not block P1-2. No application, schema,
DB, migration or compose changes were made by P0-2 or P0-3.

## 10. P0-3 decision lock (2026-12-25)

P0-3 reviewed the P0-2 report and locked the model, rules and UX decisions
below in `docs/design.md` (version 1.1, D15-D21 in Section 1.6 and Section 17)
and in `prototype/solver-p0/README.md`. No application, prototype, schema, DB,
migration or compose changes were made.

### 10.1 Approved decisions

- **Approved P0-3 package:** hard weekly limit default 16 hours with optional
  per-teacher override (Q-01 approval metadata remains open); Sport 2h per class
  per week with no padding (D14); keep the current S-03 heavy-subject rule;
  pre-solve capacity/shortage reporting plus projected-load assignment warning;
  no DB change now; demo seed rebalancing deferred; timetable review notes
  **"none yet"** with school review open; soft weights provisional and
  configurable.
- **P0-2 handoff recommendations accepted:** atomic `Placement`; medium `-1`
  completeness with H-10 as the separate publish gate; S-01/S-02 gaps strictly
  between first/last lesson per day (no lunch modelling); S-04
  `occurrenceCount - 1` per class/subject/day; four positive weights
  (provisional working defaults 10/6/4/3); weekly limit 1-35 default 16;
  positive heavy threshold; six unplaced-reason categories; `@PlanningPin`
  locks with TS-08 readiness; default solve 120 s.
- **Solve-time change:** default **120 s**, configurable **1-600 s**. Long runs
  execute in the background, remain visible across navigation, and can be
  stopped by the Administrator; stopping keeps the best result found so far
  (saved as full or partial with score/reasons). This replaces the prior
  120 s cap/assumption in Q-21, BR-F19, NFR-04, AC-25/AC-29/AC-46, the
  `solver_settings` schema check and related flowcharts/sequence diagrams.
- **Heavy-subject rule:** current S-03 rule retained; threshold **2.5** and the
  exact earliness formula remain provisional and open for school confirmation
  (Q-02, Q-05). This threshold is a working value, not a school rule.
- **Demo data:** adding 7 teachers is approved only as a later task; no
  database or seed data changes now. The exact proposed SQL/diff must be shown
  and approved before any change.
- **Review notes:** recorded as **"none yet"**; school timetable review remains
  open (Q-23).
- **Documentation state:** `docs/design.md` is version 1.1 dated 25 December
  2026; closed questions Q-03/Q-04/Q-06/Q-21 are in Section 17.3, open Q-23/Q-24
  were added to Section 17.2, and `docs/design.pdf` was regenerated.

### 10.2 S-03 heavy-subject comparison evidence

The P0-3 heavy-subject comparison found that the current S-03 baseline rule
outperformed the P5-P7-only variants on the prototype comparison. Raw logs for
that comparison were not retained in the workspace, so only this qualitative
result is recorded; no numeric comparison values are claimed. Because the
baseline was preferred in the comparison, the current S-03 rule is retained
and threshold 2.5 and the exact formula remain open for school confirmation
(Q-02, Q-05).

### 10.3 Remaining open items

| Item | Status / next action |
|---|---|
| Q-01 overtime override approval metadata | Open: decide whether an approved override records a reason, approver or expiry; V1 currently assumes a plain nullable numeric override. |
| Q-02 heavy-subject threshold | Open for school confirmation: threshold 2.5 is the provisional working value; comparison is strictly greater than the configured positive threshold. |
| Q-05 heavy-subject earliness formula | Open for school confirmation: current prototype `(periodNo - 1)` per placed heavy lesson is retained provisionally. |
| Q-23 school timetable review | Open: review notes are **"none yet"**. |
| Q-24 demo/seed staffing plan | Open/deferred: exact SQL/diff must be shown and approved before any database or seed change. |
| Timefold starter/Jackson alignment | P5 backend smoke test when Timefold is added; Timefold 2.9.0 matches Spring Boot 4.2.0 / Java 21 at build/dependency level. |
| Other design questions | Q-07-Q-20 and Q-22 remain in `docs/design.md` Section 17.2. |

### 10.4 Approved demo seed plan (not applied)

The later demo-seed rebalancing plan is approved in principle only:

- add 7 same-subject teachers (AR, EN, EPS, FR, INFO, MATH, PHY);
- staff 11 unstaffed offerings;
- redistribute 67 excess periods so all teachers are at or below 16 hours;
- approved per-teacher overrides are an alternative where appropriate.

No database or seed change is made now and `V1__init.sql` is untouched. The
exact proposed SQL/diff must be shown and approved before any change.

### 10.5 Related main-app change (committed separately)

The frontend `AssignTeacherDialog` already warns when projected load
`weeklyHours + assignedHours > 16`, with matching strings updates and lint/build
passing (commit `1789447`, following `9f5c989`). This is the projected-load
assignment warning accepted above; it is committed separately from the P0
prototype and P0-3 documentation changes.
