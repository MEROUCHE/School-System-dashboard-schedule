# Solver P0 prototype (throwaway)

Standalone, throwaway Timefold Solver prototype for roadmap tasks **P0-1** and
**P0-2**. It is deliberately independent of `backend/` and `frontend/`: nothing
in the main application depends on this module, and the prototype does not
touch the database or `V1__init.sql`.

> **Scope: P0-2 only.** The module implements experimental Section 7.3 hard
> rules H-01..H-08 and soft rules S-01..S-05, an independent post-solve hard-rule
> validator and score evaluator, deterministic partial-solution reasons, weight
> experiments, and single-solve benchmarks. Weights, thresholds, hours and
> limits are fictional experiment placeholders; they are **not** school rules.
> The P0 exit gate (decision lock) is **P0-3** and has not been done yet.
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
# Unit and integration tests (55 tests; the 20-class test solves for 20 s)
mvn -f prototype/solver-p0/pom.xml test

# Default 2-second solve of the 2-class baseline dataset
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--seconds 2"

# Built-in scenarios: two-class | four-class | twenty-class | impossible-daily-limit
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--scenario four-class --seconds 10 --seed 1 --no-grid"
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--scenario twenty-class --seconds 30 --seed 1 --no-grid"
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--scenario impossible-daily-limit --seconds 5 --seed 1 --no-grid"

# Custom dataset and 1-120 s normal solve budget
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--dataset path/to/dataset.json --seconds 5"

# Weight experiment: classGap,teacherGap,heavySubject,subjectSpread,weeklyWarning
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--scenario four-class --seconds 20 --seed 1 --weights 50,10,2,1,5 --no-grid"

# Benchmark (1-600 s): one solve records first initialized/hard-valid/complete times
# and the best score observed at each checkpoint (default 30,120,600 filtered to budget)
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--scenario twenty-class --benchmark --seconds 600 --seed 1 --no-grid"
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--scenario four-class --benchmark --seconds 5 --seed 1 --checkpoints 1,3,5 --no-grid"

# Export a 2-minute 20-class result to a self-contained readable HTML report
# (class + teacher weekly grids, gap/spread/late-heavy summaries)
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--scenario twenty-class --seconds 120 --seed 1 --no-grid --html prototype/solver-p0/reports/twenty-class-120s-seed-1.html"

# Usage
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--help"
```

On PowerShell, keep `"-Dexec.args=..."` as one quoted argument. Normal solves
accept 1-120 s; `--benchmark` accepts 1-600 s so the 2-minute and 10-minute
checkpoints can be observed in one uninterrupted solve.

## Fictional datasets and scenarios

All names, dates, coefficients, weekly hours, weights, thresholds and limits
are illustrative experiment placeholders, not official school data, recommended
defaults or school rules.

| Scenario | Contents |
|---|---|
| `two-class` (default, `dataset.json`) | Section 11 dataset: 2 classes x 10 periods (20 lessons), 4 teachers shared across both classes, 4 rooms (1 lab, 1 computer room, 2 home rooms), 34 enabled slots of 35 (`TS35` disabled), 2 unavailability rows (T1), weights 10/6/4/3/5, weekly warning limit 6, heavy threshold 2.5, solve limit 120 s |
| `four-class` | 4 classes x 30 periods (120 lessons), 7 subjects, 11 shared teachers (each teaches at least 2 classes), 1 shared lab, 1 shared computer room, 4 home rooms, 34 enabled slots, 2 unavailable slots per teacher (22 rows), weekly warning limit 12 |
| `twenty-class` | 20 classes x 30 periods (600 lessons), 7 subjects, 30 shared teachers (each teaches at least 3 classes), 3 shared labs, 3 shared computer rooms, 20 home rooms, 34 enabled slots, 2 unavailable slots per teacher (60 rows), weekly warning limit 20 |
| `impossible-daily-limit` | 2 classes x 10 periods (20 lessons); `T-MATH-1` teaches 8 MATH periods (4 per class) with a fictional daily limit of 1 over 5 teaching days, so at least 3 MATH occurrences cannot be placed without violating H-08. Fixed expected outcome: 17/20 placed, `0hard/-3medium/-4soft`, 3 unplaced `DAILY_LIMIT` reasons |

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
- `SolverSettings` holds the five positive weights (`classGapWeight`,
  `teacherGapWeight`, `heavySubjectWeight`, `subjectSpreadWeight`,
  `weeklyWarningWeight`), `weeklyHoursWarningLimit`,
  `heavySubjectCoefficientThreshold` and `solveTimeLimitSeconds`.
- `DatasetLoader` validates references, uniqueness (including duplicate
  unavailability rows, which Timefold would reject as duplicate facts) and
  limits, then expands curriculum weekly hours into lesson occurrences.

## Rules implemented (experimental)

`TimetableConstraintProvider` implements the rules; score levels are hard, then
medium completeness, then weighted soft penalties. All hard penalties use one
hard unit per violation unit. `HardRuleValidator` independently duplicates
H-01..H-08 directly from the domain objects and never reads the Timefold score.

| ID | Constraint | Penalty / measure (provisional) |
|---|---|---|
| H-01 | One placement per lesson: both slot and room, or neither | 1 hard per partially placed lesson |
| H-02 | No class clash | `count - 1` hard per class/slot |
| H-03 | No teacher clash across all classes | `count - 1` hard per teacher/slot |
| H-04 | No room clash | `count - 1` hard per room/slot |
| H-05 | Enabled slots only | 1 hard per lesson in a disabled slot |
| H-06 | Teacher unavailability | 1 hard per lesson in an unavailable slot (duplicate rows do not stack) |
| H-07 | Required room type, otherwise class home room | 1 hard per mismatched placed lesson; capacity not checked |
| H-08 | Teacher daily limit (blank = no limit) | `count - dailyMax` hard per teacher/day above the limit |
| - | Completeness objective (not a publish rule) | `-1` medium per lesson that is not fully placed |
| S-01 | Class gaps | empty periods strictly between first and last placed lesson of a class per day x `classGapWeight` |
| S-02 | Teacher gaps | same measure per teacher per day x `teacherGapWeight` |
| S-03 | Heavy subjects early | `(periodNo - 1)` per placed lesson whose coefficient is strictly greater than threshold x `heavySubjectWeight` |
| S-04 | Spread subject hours | `count - 1` per class/subject/day with repeated occurrences x `subjectSpreadWeight` |
| S-05 | Weekly limit warning | `(scheduledPeriods - limit)` when strictly above the limit x `weeklyWarningWeight`; also reported in the warning list |

These measures, weights and thresholds are provisional P0-2 experiment choices
for design questions Q-01..Q-03 and Q-21; P0-3 must accept or change them. They
do not block solving or publishing (S-05 is soft and warning-only).

## Independent scoring and unplaced reasons

- `ScoreEvaluator` recomputes the full hard/medium/soft score and per-criterion
  breakdown, placed/unplaced counts and weekly warnings from the solution. Tests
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
  heuristic, not a proof of infeasibility; P0-3 should review its wording and
  edge cases.

## HTML export

`--html <path>` writes the final solution (normal solve or benchmark) to a
self-contained UTF-8 HTML file with inline CSS and no external assets. It
contains:

- run/score summary, weekly-limit warnings and unplaced reasons when present;
- class gap (S-01), teacher gap (S-02), repeated subjects in a day (S-04) and
  late heavy lessons (S-03) summaries and details;
- a weekly grid for every class and every teacher, with gap periods highlighted
  and disabled slots marked.

The detail helpers live in `ScoreEvaluator` (`classGapDetails`,
`teacherGapDetails`, `repeatedSubjectsInDay`, `lateHeavyLessons`) and match the
independent score report; a "late heavy lesson" is a placed heavy lesson after
P1 (`periodNo > 1`), the placements that incur the S-03 earliness penalty.
`HtmlReportExporterTest` covers summary parity, HTML escaping, file writing and
that a 20-class export contains 20 class grids and 30 teacher grids.

The checked-in example from a 120 s `twenty-class` solve (seed 1) is
[`reports/twenty-class-120s-seed-1.html`](reports/twenty-class-120s-seed-1.html):
600/600 placed, `0hard/0medium/-2645soft`, independent evaluator MATCH, hard
rules PASS (8 class gaps, 87 teacher gaps, 113 repeated subject occurrences in
105 class/subject/day groups, 159 late heavy lessons / 416 earliness units).

## Tests

`mvn -f prototype/solver-p0/pom.xml test` runs 55 tests:

- `DatasetLoaderTest` (16): baseline dataset, loader validation and weekly weight.
- `HardRuleValidatorTest` (11): H-01..H-08 invalid states, penalty units, partial placements.
- `ScoreEvaluatorTest` (6): soft measures, strict limits/thresholds, weight overrides and Timefold parity.
- `UnplacedReasonAnalyzerTest` (8): all six reason categories plus determinism/sorting and search fallback.
- `SmokeSolveTest` (3): 2-class solve, grids, version resolution.
- `P02SolveIntegrationTest` (7): 2-, 4- and 20-class feasibility/score parity, impossible scenario across seeds, locks, benchmark checkpoints.
- `HtmlReportExporterTest` (4): summary totals, class/teacher grids, 20-class coverage, escaping and HTML file writing.

## Results and next step

See [`REPORT.md`](REPORT.md) for the P0-2 evidence report: test results, 4-class
and 20-class benchmark checkpoints across seeds, weight experiments, impossible
case reasons, compatibility findings and open questions for **P0-3**.
