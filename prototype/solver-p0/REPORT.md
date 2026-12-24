# P0-2 report - Timefold rules, validation and benchmarks

Date: 2026-12-24
Branch: `feature/p0-2-solver-rules` (based on P0-1 commit `ced0e3b`)
Status: P0-2 experimental rules implemented and tested on branch
`feature/p0-2-solver-rules` (not pushed); **P0-3 decision lock is not done**.

This is the P0-2 evidence report, not the P0 exit-gate report. The constraint
model, soft measures, weights and reason heuristics below are **experimental
prototype choices** for review in P0-3. They are not locked rules, recommended
defaults or school rules. Nothing in `backend/`, `frontend/`, the database,
`V1__init.sql` or compose files was changed.

## 1. Scope delivered

- Experimental Timefold implementation of hard rules H-01..H-08 and soft rules
  S-01..S-05, with all five soft weights and the weekly warning limit read from
  `SolverSettings`.
- Independent post-solve hard-rule validation (`HardRuleValidator`) and
  independent score/measure/warning evaluation (`ScoreEvaluator`), each
  duplicating the rule logic without reading Timefold's score.
- Deterministic partial-solution analysis (`UnplacedReasonAnalyzer`) using the
  six stable design categories.
- Fictional datasets: 2-class baseline, 4-class and 20-class heavy-load
  scenarios (30 periods per class, shared teachers, limited labs/computer rooms,
  teacher unavailability), and a deliberately impossible daily-limit scenario.
- Weight experiments, a single-solve benchmark harness that captures first
  initialized / hard-valid / complete times and checkpoint scores up to 10
  minutes, multi-seed 20-class results, and a Timefold 2.9.0 / Spring Boot 4.2.0
  compatibility check.
- 51 automated tests, all passing.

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
   partially placed lessons (597/600 placed, `-3hard/-3medium`) because
   construction/local search had to move both variables separately. The model
   now has one planning variable, `Placement(TimeSlot, Room)`, whose value range
   is every complete pair of enabled slot and room. `Lesson.getTimeSlot()` and
   `getRoom()` are derived views; `isPlaced()` is true only when both are set.
   `Placement` still permits null components so tests and the independent
   validator can represent H-01 inconsistent states; the solver itself only
   chooses complete placements or `null`.
2. **Locks.** `Lesson.isLocked()` is a Timefold `@PlanningPin`. A locked lesson
   is pinned to its placement. P0-2 only tests pinning; readiness check TS-08
   (invalid locks block solving) belongs to P5.
3. **Completeness score level.** Hard violations occupy `hard`; an unplaced or
   partially placed lesson costs `-1medium` so the solver maximises
   completeness before soft preferences; weighted S-01..S-05 penalties occupy
   `soft`. H-09 in the design is a publish gate, not a solver constraint.
4. **Settings as a problem fact.** `TimetableSolution.solverSettings` is exposed
   as a singleton problem-fact collection (`getSolverSettingsList()`) so soft
   constraints can `join(SolverSettings.class)` and read overridden weights.
   `SolverSettings` gained `weeklyWarningWeight`; `dataset.json` and the loader
   validate it as a positive value (fictional default 5).
5. **`forEachIncludingUnassigned`.** Confirmed again in P0-2: Timefold 2.9.0's
   plain `forEach(Lesson.class)` skips unplaced/partially placed lessons during
   construction. H-01, H-05, H-06 and the medium completeness constraint use
   `forEachIncludingUnassigned(Lesson.class)`.
6. **Hard penalty units.** Every hard violation unit costs one hard unit in both
   `TimetableConstraintProvider` and `HardRuleValidator`: H-01/H-05/H-06/H-07 =
   1 per violating lesson, clashes = `count - 1`, H-08 = `count - dailyMax`.
   Duplicate unavailability rows cannot stack H-06 because the loader rejects
   duplicate teacher/slot rows and Timefold rejects duplicate facts.

## 4. Rules as implemented (experimental)

### Hard rules H-01..H-08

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

### Soft rules S-01..S-05 (provisional measures)

| ID | Measure used in P0-2 | Weight (baseline fictional) |
|---|---|---|
| S-01 | empty periods strictly between first and last placed lesson of a class in one day | `classGapWeight = 10` |
| S-02 | same gap count per teacher per day | `teacherGapWeight = 6` |
| S-03 | `(periodNo - 1)` for each placed lesson whose coefficient is strictly greater than threshold (threshold 2.5) | `heavySubjectWeight = 4` |
| S-04 | `occurrenceCount - 1` for each class/subject/day with repeated occurrences | `subjectSpreadWeight = 3` |
| S-05 | `(scheduledPeriods - limit)` when a teacher's placed periods are strictly above the weekly limit; also reported as warnings | `weeklyWarningWeight = 5` |

Lunch break is not modelled; gaps count all empty periods between first and
last lesson. Weekly warnings count **placed** periods only. These formulas,
thresholds and weights are unresolved design questions (Q-01..Q-03, Q-21) and
must be accepted or changed in P0-3.

## 5. Test results

Command: `mvn -f prototype/solver-p0/pom.xml test`

Result: **BUILD SUCCESS - 51 tests run, 0 failures, 0 errors, 0 skipped**
(~45 s, dominated by the 20 s 20-class integration test).

| Test class | Tests | Coverage |
|---|---|---|
| `DatasetLoaderTest` | 16 | P0-1 loader cases plus `weeklyWarningWeight` positive validation/assertions |
| `HardRuleValidatorTest` | 11 | H-01 partial placements both directions; H-02 class clash; H-03 teacher clash; H-04 room clash; H-05 disabled slot; H-06 unavailability; H-07 required room type and home room; H-08 daily excess and penalty scaling |
| `ScoreEvaluatorTest` | 6 | Known-gap soft measures, strict heavy threshold (2.5 is not heavy), strict weekly limit (`>` only), multi-lesson H-02 clash + H-08 daily excess hard parity, weight override parity with Timefold |
| `UnplacedReasonAnalyzerTest` | 8 | `ROOM_TYPE_UNAVAILABLE` (none and all-occupied), `LOCKED_CONFLICT`, `DAILY_LIMIT`, `TEACHER_UNAVAILABLE`, `CLASS_SLOT_SHORTAGE`, `NO_COMMON_SLOT`, still-placeable fallback, determinism/sorting |
| `SmokeSolveTest` | 3 | 2-class solve complete with real soft score, grids, version resolution |
| `P02SolveIntegrationTest` | 7 | 2-class, 4-class and 20-class feasibility/structure/parity; impossible scenario across seeds 1 and 2; valid lock pinned; invalid lock kept and reported by independent validator; benchmark checkpoints monotonic and captured |

Independent-vs-Timefold score parity is asserted throughout: on all solved
scenarios the independent `ScoreEvaluator` matched Timefold's score exactly
(printed as `MATCH` by the CLI), and `HardRuleValidator` revalidated every
final placement without reading the Timefold score.

## 6. Scenario results

### 6.1 Deliberately impossible scenario (`impossible-daily-limit`)

Fictional setup: `T-MATH-1` teaches 8 MATH periods (4 in each of `C1`/`C2`),
daily limit 1, 5 teaching days, so at most 5 MATH periods can be placed. Both
tested seeds reach `0hard/-3medium/-4soft`, 17/20 placed, hard rules PASS, and
all three unplaced lessons report `DAILY_LIMIT` with the same context
(`teacher=T-MATH-1, enabledSlots=34, teacherUnavailableEnabledSlots=2,
teacherDailyMax=1, teacherDaysAtDailyLimit=5, ...`) and no slot/room. Reasons
are sorted by lesson id and identical across repeated analyses. The solver
never trades an H-08 violation for placing a lesson. A 5 s CLI run produced:

```text
Timefold score: 0hard/-3medium/-4soft
Independent evaluator score: 0hard/-3medium/-4soft (MATCH)
Measured wall time: 5204 ms
Placed (slot + room): 17 / 20; not fully placed: 3
Independent hard rules H-01..H-08: PASS; complete: no
Soft measures: classGaps=0, teacherGaps=0, heavyEarliness=1, subjectSpreadRepeats=0, teachersOverWeeklyLimit=0, weeklyWarningExcessPeriods=0
Weighted soft penalties: classGaps=0, teacherGaps=0, heavySubject=4, subjectSpread=0, weeklyWarning=0, total=4
Weekly-limit warnings: none
  UNPLACED C2-MATH-2 [DAILY_LIMIT] teacher=T-MATH-1, enabledSlots=34, teacherUnavailableEnabledSlots=2, teacherDailyMax=1, teacherDaysAtDailyLimit=5, homeRoom=HR2, lockedPlacedLessons=0, classPlacedLessons=7, teacherPlacedLessons=5
  UNPLACED C2-MATH-3 [DAILY_LIMIT] teacher=T-MATH-1, enabledSlots=34, teacherUnavailableEnabledSlots=2, teacherDailyMax=1, teacherDaysAtDailyLimit=5, homeRoom=HR2, lockedPlacedLessons=0, classPlacedLessons=7, teacherPlacedLessons=5
  UNPLACED C2-MATH-4 [DAILY_LIMIT] teacher=T-MATH-1, enabledSlots=34, teacherUnavailableEnabledSlots=2, teacherDailyMax=1, teacherDaysAtDailyLimit=5, homeRoom=HR2, lockedPlacedLessons=0, classPlacedLessons=7, teacherPlacedLessons=5
```

### 6.2 4-class benchmark (120 lessons)

Command (seed 1): `--scenario four-class --benchmark --seconds 5 --seed 1 --checkpoints 1,3,5 --no-grid`

- First initialized solution: **18 ms**; first hard-valid (`hard=0`): **18 ms**;
  first complete (`hard=0, medium=0`): **913 ms**.
- Checkpoints: 1 s `0hard/0medium/-397soft` (observed 913 ms, 120 placed); 3 s
  `0hard/0medium/-356soft` (observed 1756 ms); 5 s `0hard/0medium/-342soft`
  (observed 4367 ms).
- Final: 120/120 placed, independent hard rules PASS, evaluator MATCH.
  Measures: classGaps 0, teacherGaps 3, heavyEarliness 48, subjectSpreadRepeats
  24, teachersOverWeeklyLimit 3, weeklyWarningExcessPeriods 12; weighted
  penalties 0 / 18 / 192 / 72 / 60 = 342. Warnings: `T-ANG-1`, `T-HIST-1`,
  `T-SPORT-1` each 16 h vs limit 12 (excess 4) - fictional weekly limit 12.
- The 4-class scenario is feasible well inside the 120 s target (complete in
  under 1 s on this machine).

### 6.3 Weight experiments (4-class, 20 s, seed 1)

Command shape: `--scenario four-class --seconds 20 --seed 1 --weights c,t,h,s,w --no-grid`
where weights are classGap, teacherGap, heavySubject, subjectSpread,
weeklyWarning. All four runs placed 120/120, scored `0hard/0medium`, passed
independent hard rules, and matched the independent evaluator exactly.

| Weights (c,t,h,s,w) | Score | classGaps | teacherGaps | heavyEarliness | spreadRepeats | weekly excess | Soft penalties (c/t/h/s/w) |
|---|---|---|---|---|---|---|---|
| 10,6,4,3,5 (baseline) | -310 | 0 | 5 | 40 | 20 | 12 | 0/30/160/60/60 |
| 50,10,2,1,5 (class-gap heavy, heavy-subject light) | -281 | 0 | 8 | 58 | 25 | 12 | 0/80/116/25/60 |
| 5,5,20,15,5 (spread/heavy heavy, gaps light) | -1005 | 6 | 9 | 39 | 6 | 12 | 30/45/780/90/60 |
| 10,10,10,10,10 (equal weights) | -710 | 1 | 5 | 41 | 12 | 12 | 10/50/410/120/120 |

Observations (experimental, one seed and 20 s per profile):

- Changing weights changes the chosen timetable, not just the reported score:
  the spread-heavy profile cut subject spread repeats from 20 to 6 and heavy
  earliness from 40 to 39 while accepting 6 class gaps and higher weighted cost;
  the equal-weight profile cut repeats to 12; the class-gap-heavy profile
  reduced soft penalty total only because the heavy/spread weights were lower
  (teacher gaps rose 5 -> 8, heavy earliness 40 -> 58).
- Class gaps stayed at 0 in the baseline and class-gap-heavy profiles; weekly
  warning excess stayed at 12 in every profile because it is a hard-limited
  workload pattern (three shared teachers each carry 16 periods in 4 classes vs
  the fictional limit 12), not a search artefact.
- No profile is a recommended default. P0-3 must choose calibration priorities
  and record the formulas behind these measures.

### 6.4 20-class multi-seed benchmark (600 lessons, 10 minutes per seed)

Command shape: `--scenario twenty-class --benchmark --seconds 600 --seed <n> --no-grid`
(default checkpoints 30, 120, 600 s). Three seeds were run one after another
with no concurrent builds or tests; each solve ran uninterrupted for its full
budget while best-solution events were recorded.

| Seed | First initialized | First hard-valid (`hard=0`) | First complete (`hard=0, medium=0`) | 30 s score | 120 s score | 600 s score | Final score | Best events |
|---|---|---|---|---|---|---|---|---|
| 1 | 26 ms | 26 ms | 12,988 ms | `0/0/-2699` | `0/0/-2628` | `0/0/-2349` | `0hard/0medium/-2349soft` | 108 |
| 2 | 19 ms | 19 ms | 12,330 ms | `0/0/-2694` | `0/0/-2613` | `0/0/-2320` | `0hard/0medium/-2320soft` | 108 |
| 3 | 31 ms | 31 ms | 23,402 ms | `0/0/-2711` | `0/0/-2608` | `0/0/-2322` | `0hard/0medium/-2322soft` | 110 |

Checkpoint observation times and wall time (the checkpoint value is the latest
best event at or before the target time):

| Seed | 30 s observed at | 120 s observed at | 600 s observed at | Measured wall time |
|---|---|---|---|---|
| 1 | 23,451 ms (600 placed) | 119,605 ms (600 placed) | 596,439 ms (600 placed) | 600,301 ms |
| 2 | 27,834 ms (600 placed) | 112,385 ms (600 placed) | 599,937 ms (600 placed) | 600,276 ms |
| 3 | 29,423 ms (600 placed) | 119,445 ms (600 placed) | 585,878 ms (600 placed) | 600,385 ms |

All three seeds ended with **600/600 placed**, independent hard rules
H-01..H-08 **PASS**, and independent evaluator score **MATCH** with Timefold.
Final soft measures and weighted penalties (class gaps / teacher gaps / heavy
earliness / spread repeats / weekly warning excess; penalties c/t/h/s/w):

| Seed | classGaps | teacherGaps | heavyEarliness | spreadRepeats | weekly excess | Penalties (c/t/h/s/w) | Total |
|---|---|---|---|---|---|---|---|
| 1 | 5 | 59 | 399 | 103 | 8 | 50/354/1,596/309/40 | 2,349 |
| 2 | 2 | 52 | 412 | 100 | 8 | 20/312/1,648/300/40 | 2,320 |
| 3 | 2 | 58 | 399 | 106 | 8 | 20/348/1,596/318/40 | 2,322 |

Weekly warnings were identical for all seeds: `T-MATH-1=24h (limit 20, excess 4)`
and `T-MATH-2=24h (limit 20, excess 4)`; those two teachers carry 4 classes x 6
MATH periods = 24 periods under the fictional scenario, so 40 soft penalty
(8 excess x weight 5) is structural.

Observations:

- **First feasible (complete) timetable:** 12.3 s (seed 2), 13.0 s (seed 1) and
  23.4 s (seed 3). The first initialized solution appeared in 19-31 ms and was
  already hard-valid (`hard=0`) but still had unplaced lessons (`medium < 0`);
  the first *complete* solution is the meaningful "first feasible" time. All
  three seeds are comfortably inside the 120 s target.
- **Score trajectory:** 30 s `-2694` to `-2711`; 120 s `-2608` to `-2628`;
  600 s `-2320` to `-2349`. Local search kept improving the complete,
  hard-valid solution across all checkpoints; there is no seed that failed to
  find a feasible timetable or ended with a hard or medium penalty.
- **Diff between seeds after 10 minutes** is small (29 soft units, about 1.2%),
  and the soft-measure mix is similar (2-5 class gaps, 52-59 teacher gaps,
  399-412 heavy earliness, 100-106 spread repeats, 8 weekly excess).
- **Diminishing returns:** 30 s -> 120 s gained 66-86 soft units; 120 s -> 600 s
  gained 241-283 soft units. The 600 s runs are experimental evidence for the
  requested 10-minute checkpoint; the production target remains 120 s unless
  P0-3 changes it.

## 7. Timefold 2.9.0 vs Spring Boot 4.2.0 / Java 21 compatibility

Finding: **compatible at the build/dependency level**. The backend itself was
not modified; P0-2 must stay inside `prototype/solver-p0/`. In addition to the
POM inspection below, a throwaway project outside the repository under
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

## 8. Design differences and open questions for P0-3

1. **Atomic `Placement` planning variable** replaces P0-1's separate
   `timeSlot`/`room` variables; the P0-3 decision log should accept this model
   or require a different search design.
2. **Medium completeness level** (`-1medium` per not fully placed lesson) is a
   P0-2 addition to prioritise completeness. Confirm that completeness should
   remain a medium score level rather than a separate objective.
3. **Soft formulas are provisional** (Section 4): gap definition and
   lunch-break handling (S-01/S-02), heavy earliness measure (S-03), spread
   measure (S-04), and whether S-05 counts placed periods vs derived load (S-05)
   are open in Q-01..Q-03, Q-21.
4. **Fifth soft weight.** `weeklyWarningWeight` was added (baseline placeholder
   5) so S-05 is weighted like the other soft rules. P0-3 must lock the
   `solver_settings` shape (number/names of weights) for P2-7.
5. **Unplaced reason analyzer is a heuristic.** Counterfactual relaxation order
   (locks, daily limit, then single-factor unavailability/room/class, else
   `NO_COMMON_SLOT`) and the deterministic context string produce stable,
   testable reasons, but are not a proof of infeasibility. `NO_COMMON_SLOT` is
   also the fallback when the final partial placement still has a legal
   position (search quality). Confirm category semantics and whether full
   context belongs in persistence.
6. **Invalid locked placement.** P0-2 keeps a pinned invalid lesson and reports
   it through the independent validator (tested for H-06). P5 must implement
   TS-08 blocking readiness before solving.
7. **120 s budget vs 10-minute benchmark.** Normal CLI solves cap at 120 s;
   `--benchmark` allows up to 600 s to observe the requested 10-minute
   checkpoint in one uninterrupted solve. P0-3 should confirm whether the 10
   minute run is purely an experiment or changes the production 120 s target.
8. **Spring Boot starter integration** (Jackson order, autoconfiguration) needs
   a backend-side smoke check when P5 adds the dependency.
9. **Weekly warning limit semantics.** The warning checks placed scheduled
   periods against the global limit; the design's BR-E07/P3-8 derives load from
   active assignments. P0-3 should align whether the solver warning uses placed
   periods (current) and how it maps to the P2/P3 derived weekly hours.

## 9. Next step

**P0-3** - review and lock the constraint model, scoring hooks and decision log
above; resolve domain-shaping open questions (thresholds and weights may remain
configurable). No application, schema, DB, migration or compose changes were
made by P0-2.
