# Solver P0 prototype (throwaway)

Standalone, throwaway Timefold Solver prototype for roadmap tasks **P0-1**,
**P0-2** and the **P0-3** decision lock. It is deliberately independent of
`backend/` and `frontend/`: nothing in the main application depends on this
module, and the prototype does not touch the database or `V1__init.sql`.

> **Scope: P0-2 implementation with P0-3 decision lock complete.** The module
> implements Section 7.3 hard rules H-01..H-09 and soft rules S-01..S-04, an
> independent post-solve hard-rule validator and score evaluator,
> deterministic partial-solution reasons, weight experiments, and single-solve
> benchmarks. The teacher weekly limit is a hard rule: default 16 periods,
> configurable 1-35, with an optional per-teacher overtime override. Fictional
> scenarios use Sport = 2 periods/week without padding other subjects to 30
> periods. The P0-3 decision lock is **done** (2026-12-25): the model, rules and
> hooks are accepted in `docs/design.md` (Section 1.6 D01-D21 and Section 17)
> and recorded in `REPORT.md` Section 10. Soft rules S-01/S-02/S-04 and the four
> provisional configurable weights (working defaults 10/6/4/3) are accepted;
> S-03 keeps the current `(periodNo - 1)` measure but threshold 2.5 and the
> exact formula remain open for school confirmation (Q-02, Q-05); Q-01
> override approval metadata, Q-23 review notes ("none yet") and Q-24 demo seed
> details remain open/deferred. Solve time is 1-600 s, default 120 s, with
> background execution and Stop keeping the best result. Demo seed
> rebalancing is approved only as a later task and no DB/seed change was made.
> Readiness checks TS-01..TS-10 and manual-edit/publish workflows remain for P5.

## Versions and toolchain

| Item | Version |
|---|---|
| Java runtime used | Oracle JDK 25 LTS (25+37-LTS-3491) |
| Java compile target | 21 (`maven.compiler.release=21`) |
| Maven | 3.9.12 |
| Timefold Solver | 2.9.0 (`timefold-solver-core`; 2.10.0-rc-1 is a pre-release and is not used) |
| Jackson databind | 2.23.1 |
| JUnit Jupiter | 5.14.5 |
| SLF4J Simple | 2.0.20 |

Spring Boot compatibility check (from Maven Central POMs, not from an app
integration test): Timefold Solver 2.9.0 is built against
`spring-boot-dependencies` **4.2.0** and `maven.compiler.release=21`, which
matches the backend's Spring Boot 4.2.0 / Java 21 baseline. Its starter uses
Spring Boot 4 modular artifacts and Jackson 3 (`tools.jackson`). See
`REPORT.md` for the detail and the one version-alignment caveat (Jackson BOM
3.3.0 vs Spring Boot 4.2.0's managed 3.1.8).

## Run

From the repository root:

```powershell
# Unit and integration tests (66 tests; the 20-class test solves for 20 s)
mvn -f prototype/solver-p0/pom.xml test

# Default 2-second solve of the 2-class baseline dataset
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--seconds 2"

# Built-in scenarios: two-class | four-class | twenty-class | impossible-daily-limit
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--scenario four-class --seconds 10 --seed 1 --no-grid"
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--scenario twenty-class --seconds 30 --seed 1 --no-grid"
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--scenario impossible-daily-limit --seconds 5 --seed 1 --no-grid"

# Custom dataset and 1-120 s normal solve budget
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--dataset path/to/dataset.json --seconds 5"

# Weight experiment: classGap,teacherGap,heavySubject,subjectSpread
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--scenario four-class --seconds 20 --seed 1 --weights 50,10,2,1 --no-grid"

# Override the global hard weekly limit (default 16, range 1-35; per-teacher
# overrides in dataset JSON still take precedence)
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--scenario four-class --seconds 10 --seed 1 --weekly-limit 12 --no-grid"

# Benchmark (1-600 s): one solve records first initialized/hard-valid/complete times
# and the best score observed at each checkpoint (default 30,120,600 filtered to budget)
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--scenario twenty-class --benchmark --seconds 600 --seed 1 --no-grid"
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--scenario four-class --benchmark --seconds 5 --seed 1 --checkpoints 1,3,5 --no-grid"

# Export a 2-minute 20-class result to a self-contained readable HTML report
# (staffing check, teacher weekly load, class + teacher grids, gap/spread/late-heavy summaries)
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--scenario twenty-class --seconds 120 --seed 1 --no-grid --html prototype/solver-p0/reports/twenty-class-120s-seed-1.html"

# Usage
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--help"
```

On PowerShell, keep `"-Dexec.args=..."` as one quoted argument. The throwaway
CLI was not changed by P0-3: its normal solves still accept 1-120 s and
`--benchmark` accepts 1-600 s so the 2-minute and 10-minute checkpoints can be
observed in one uninterrupted solve. The P0-3 production design (P5) specifies
one configurable 1-600 s budget (default 120 s) running in the background with
Stop keeping the best result found so far.

## Fictional datasets and scenarios

All names, dates, coefficients, weekly hours, weights, thresholds and limits
are illustrative experiment placeholders, not official school data, recommended
defaults or school rules.

| Scenario | Contents |
|---|---|
| `two-class` (default, `dataset.json`) | Section 11 baseline walk-through fixture: 2 classes x 10 periods (20 lessons, no SPORT entry), 4 teachers shared across both classes, 4 rooms (1 lab, 1 computer room, 2 home rooms), 34 enabled slots of 35 (`TS35` disabled), 2 unavailability rows (T1), weights 10/6/4/3, global hard weekly limit 16 (default), no teacher overrides, heavy threshold 2.5, solve limit 120 s |
| `four-class` | 4 classes x 28 periods (112 lessons; 7 subjects including Sport 2h, no padding), 11 shared teachers all within the 16-period weekly hard limit (ANG and HIST teachers at exactly 16h), 1 shared lab, 1 shared computer room, 4 home rooms, 34 enabled slots, 2 unavailable slots per teacher (22 rows), global hard weekly limit 16 |
| `twenty-class` | 20 classes x 28 periods (560 lessons; 7 subjects including Sport 2h, no padding), 38 shared teachers staffed within the 16-period weekly hard limit (10 MATH at 12h; 5 each of PHY/TECH/ANG/HIST/ARTS at 16h; 3 SPORT at 14/14/12h), 3 shared labs, 3 shared computer rooms, 20 home rooms, 34 enabled slots, 2 unavailable slots per teacher (76 rows), global hard weekly limit 16 |
| `impossible-daily-limit` | 2 classes x 10 periods (20 lessons, no SPORT); `T-MATH-1` teaches 8 MATH periods (4 per class) with a fictional daily limit of 1 over 5 teaching days, so at least 3 MATH occurrences cannot be placed without violating H-08. Fixed expected outcome: 17/20 placed, `0hard/-3medium/-4soft`, 3 unplaced `DAILY_LIMIT` reasons |

`dataset.json`, `DatasetLoader` and `FictionalDatasets` still validate dataset
integrity only; readiness checks TS-01..TS-10 are outside P0-2.

## Model

- Fixed facts: `AcademicYear`, `SchoolClass`, `Subject`, `Teacher`,
  `TeacherUnavailability`, `Room`, `TimeSlot`, `TeachingAssignment`,
  `SolverSettings`.
- Planning entity: `Lesson` - one required period occurrence. Its single
  planning variable is `Placement(TimeSlot, Room)`, chosen from
  `placementRange` (all complete pairs of enabled slots and rooms). Slot and
  room are derived views (`getTimeSlot()`, `getRoom()`); a lesson is placed
  only when both are present.
- **Atomic placement:** because slot and room move together, the solver never
  searches through half-placed lessons. `Placement` still permits null
  components so the independent validator and tests can construct the H-01
  inconsistent states that malformed data or manual edits could introduce.
- **Locking:** a placed lesson can be pinned (`@PlanningPin isLocked()`); the
  solver keeps its placement. Unplaced lessons are never locked.
- Planning solution: `TimetableSolution` - problem facts, lesson list and
  `HardMediumSoftScore`. `solverSettings` is exposed to constraints as a
  singleton problem-fact collection (`getSolverSettingsList()`) so soft
  constraints can `join(SolverSettings.class)`.
- `SolverSettings` holds the four positive weights (`classGapWeight`,
  `teacherGapWeight`, `heavySubjectWeight`, `subjectSpreadWeight`),
  `weeklyHoursLimit` (hard global limit, default 16, range 1-35),
  `heavySubjectCoefficientThreshold` and `solveTimeLimitSeconds`. It exposes
  `effectiveWeeklyLimit(Teacher)` = teacher override when set, otherwise the
  global limit.
- `Teacher` carries an optional nullable `weeklyMaxHours` approved overtime
  override (1-35; null = use global limit).
- `DatasetLoader` validates references, uniqueness (including duplicate
  unavailability rows, which Timefold would reject as duplicate facts) and
  limits, then expands curriculum weekly hours into lesson occurrences. JSON
  `weeklyHoursLimit` is optional and defaults to 16.

## Rules implemented (P0-2 prototype; model accepted by P0-3)

`TimetableConstraintProvider` implements the rules; score levels are hard, then
medium completeness, then weighted soft penalties. All hard penalties use one
hard unit per violation unit. `HardRuleValidator` independently duplicates
H-01..H-09 directly from the domain objects and never reads the Timefold score.

| ID | Constraint | Penalty / measure (P0-2 prototype; P0-3 accepted) |
|---|---|---|
| H-01 | One placement per lesson: both slot and room, or neither | 1 hard per partially placed lesson |
| H-02 | No class clash | `count - 1` hard per class/slot |
| H-03 | No teacher clash across all classes | `count - 1` hard per teacher/slot |
| H-04 | No room clash | `count - 1` hard per room/slot |
| H-05 | Enabled slots only | 1 hard per lesson in a disabled slot |
| H-06 | Teacher unavailability | 1 hard per lesson in an unavailable slot (duplicate rows do not stack) |
| H-07 | Required room type, otherwise class home room | 1 hard per mismatched placed lesson; capacity not checked |
| H-08 | Teacher daily limit (blank = no limit) | `count - dailyMax` hard per teacher/day above the limit |
| H-09 | Teacher weekly hard limit (per-teacher `weeklyMaxHours` override when set, else global `weeklyHoursLimit`, default 16) | `placedPeriods - effectiveLimit` hard per teacher when strictly above the limit |
| - | Completeness objective (not a publish rule) | `-1` medium per lesson that is not fully placed |
| S-01 | Class gaps | empty periods strictly between first and last placed lesson of a class per day x `classGapWeight` |
| S-02 | Teacher gaps | same measure per teacher per day x `teacherGapWeight` |
| S-03 | Heavy subjects early | `(periodNo - 1)` per placed lesson whose coefficient is strictly greater than threshold x `heavySubjectWeight` |
| S-04 | Spread subject hours | `count - 1` per class/subject/day with repeated occurrences x `subjectSpreadWeight` |

Hard rules H-01..H-09 must never be violated in a solved or saved timetable;
the weekly limit is enforced by the solver and independently revalidated, never
downgraded to a soft warning. `StaffingShortageAnalyzer` reports, per subject,
required periods, effective teacher capacity, teachers over their limit and
shortfall periods when staffing cannot satisfy H-09; fictional scenarios add
enough teachers to avoid shortages (or report them when they do not).

P0-3 accepted the S-01/S-02 gap measures, the S-04 repeated-occurrence measure
and the four positive configurable weights (working defaults 10/6/4/3) as
provisional, not school rules (D17). The current S-03 measure
`(periodNo - 1)` per placed heavy lesson is retained provisionally; threshold
2.5 and the exact formula remain open for school confirmation (Q-02, Q-05).
Soft rules never block solving or publishing. The global hard weekly limit
default (16), range 1-35 and H-09 rule are settled; pre-solve capacity/shortage
reporting and the projected-load assignment warning are approved. Only the
optional per-teacher override approval metadata remains open under Q-01.

## Independent scoring and unplaced reasons

- `ScoreEvaluator` recomputes the full hard/medium/soft score and per-criterion
  breakdown (S-01..S-04) and placed/unplaced counts from the solution. Tests
  assert exact score parity with Timefold's `SolutionManager.update(...)` and
  with solved results.
- `UnplacedReasonAnalyzer` explains each unplaced lesson deterministically,
  sorted by lesson id, with a stable context string. It uses counterfactual
  relaxations against the final partial placement in priority order:
  `ROOM_TYPE_UNAVAILABLE` if no matching room exists; `LOCKED_CONFLICT` if
  relaxing locked occupancy makes it placeable; `DAILY_LIMIT` if relaxing the
  daily limit explains it; then single-factor `TEACHER_UNAVAILABLE`,
  `ROOM_TYPE_UNAVAILABLE` (matching rooms occupied) or `CLASS_SLOT_SHORTAGE`;
  otherwise `NO_COMMON_SLOT`. A still-placeable unplaced lesson falls back to
  `NO_COMMON_SLOT` as a search-quality indicator. The analyzer is a P0-2
  heuristic, not a proof of infeasibility; P0-3 approved its six stable reason
  categories with context and deterministic sorting, documenting the
  counterfactual order as a heuristic (D18).

## HTML export

`--html <path>` writes the final solution (normal solve or benchmark) to a
self-contained UTF-8 HTML file with inline CSS and no external assets. It
contains:

- run/score summary and unplaced reasons when present;
- staffing check under the hard weekly limit (required periods, effective
  capacity, shortfall per subject) and teacher weekly load against each
  teacher's effective limit (H-09);
- class gap (S-01), teacher gap (S-02), repeated subjects in a day (S-04) and
  late heavy lessons (S-03) summaries and details;
- a weekly grid for every class and every teacher, with gap periods highlighted
  and disabled slots marked.

The detail helpers live in `ScoreEvaluator` (`classGapDetails`,
`teacherGapDetails`, `repeatedSubjectsInDay`, `lateHeavyLessons`) and match the
independent score report; a "late heavy lesson" is a placed heavy lesson after
P1 (`periodNo > 1`), the placements that incur the S-03 earliness penalty.
`HtmlReportExporterTest` covers summary parity, HTML escaping, file writing and
that a 20-class export contains 20 class grids and 38 teacher grids plus the
staffing and teacher-load sections.

The checked-in example from a 120 s `twenty-class` solve (seed 1) is
[`reports/twenty-class-120s-seed-1.html`](reports/twenty-class-120s-seed-1.html):
560/560 placed, `0hard/0medium/-1694soft`, independent evaluator MATCH, hard
rules H-01..H-09 PASS, staffing sufficient for every subject, 58 grids (20
classes + 38 teachers). Soft measures: class gaps 5, teacher gaps 32, heavy
earliness 285, subject spread repeats 104 (weighted penalties 50 / 192 / 1140 /
312, total 1694).

## Tests

`mvn -f prototype/solver-p0/pom.xml test` runs 66 tests:

- `DatasetLoaderTest` (20): baseline dataset, loader validation, weekly hard limit default/range/override and Sport fixture assumptions.
- `HardRuleValidatorTest` (13): H-01..H-09 invalid states, penalty units, partial placements.
- `StaffingShortageAnalyzerTest` (4): sufficient staffing, per-subject shortfalls, overload counting and shortage reporting.
- `ScoreEvaluatorTest` (6): soft measures, strict thresholds, weight overrides and Timefold parity.
- `UnplacedReasonAnalyzerTest` (8): all six reason categories plus determinism/sorting and search fallback.
- `SmokeSolveTest` (3): 2-class solve, grids, version resolution.
- `P02SolveIntegrationTest` (7): 2-, 4- and 20-class feasibility/score parity, impossible scenario across seeds, locks, benchmark checkpoints.
- `HtmlReportExporterTest` (5): summary totals, class/teacher grids, 20-class/38-teacher coverage, staffing/load sections, escaping and HTML file writing.

## Results and next step

See [`REPORT.md`](REPORT.md) for the P0-2 evidence report (test results,
4-class and 20-class benchmark checkpoints, impossible case reasons and
compatibility findings) and Section 10 for the **P0-3 decision lock**
(approved decisions, S-03 heavy-subject comparison evidence, remaining open
items, approved-but-not-applied demo seed plan and related committed frontend
projected-load warning). P0 is complete; the next global roadmap task is
**`P1-2`** - Authentication backend (deployment blocker), followed by `P1-3`
and `P1-4` before any deployment. No application, schema, DB or migration
changes were made by P0-3.
