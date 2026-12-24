# P0-1 scaffold report — Timefold prototype

Date: 2026-12-24
Branch: `feature/p0-1-solver-prototype`
Status: P0-1 scaffold verified; no commit or push.

This is the P0-1 evidence report, not the P0 exit-gate report. Section 7.3 rules,
weight experiments, partial-solution reasons and the 120 s benchmark belong to
P0-2; the decision lock belongs to P0-3.

## Versions

| Item | Version |
|---|---|
| Java runtime | Oracle JDK 25 LTS (25+37-LTS-3491) |
| Java compile target | 21 |
| Maven | 3.9.12 |
| Timefold Solver | 2.9.0 (latest stable; `2.10.0-rc-1` is a pre-release) |
| Jackson databind | 2.23.1 |
| JUnit Jupiter | 5.14.5 |
| SLF4J Simple | 2.0.20 |

## Tests

Command: `mvn -f prototype/solver-p0/pom.xml clean test`

Result: **BUILD SUCCESS — 17 tests run, 0 failures, 0 errors, 0 skipped.**

- `DatasetLoaderTest` (14 tests): exact dataset counts, curriculum expansion to
  10 lessons per class / 20 total, shared teachers and single lab, enabled-slot
  range excluding `TS35`, placeholder settings and strict heavy threshold, and
  rejection of unknown home room, unknown teacher/time slot in unavailability,
  missing assignment, teacher outside specialty, unmatched room type, duplicate
  teacher email, solve-time limit above 120 s and malformed JSON.
- `SmokeSolveTest` (3 tests): Timefold boots and fills both planning variables
  for all 20 lessons within the one-second smoke budget with score
  `0hard/0medium/0soft`; both class grids are printed with all lessons fully
  placed; build-filtered prototype/Timefold versions are resolved.

## CLI smoke run

Command: `mvn -q -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--seconds 2"`

Result: exit 0, measured wall time **2169 ms** for the 2-second budget,
score `0hard/0medium/0soft`, **20 / 20** lessons fully placed.

> **No Section 7.3 rule is active.** Only two smoke-only placeholder constraints
> (penalise an unassigned time slot or room) run. With no clash, room-type,
> availability or soft objective, Timefold assigns every lesson to the first
> value of each range (`TS1`, `R1`). The grids below are toolchain evidence,
> deliberately not a rule-valid timetable; P0-2 implements the real rules.

```text
=== P0-1 Timefold prototype (throwaway; independent of the main app) ===
Prototype version: 0.1.0-SNAPSHOT
Timefold Solver: 2.9.0
Java runtime: 25 (Oracle Corporation)
Java compile target: 21
Dataset: classpath:/dataset.json

Scenario: Fictional P0-1 prototype dataset - Lycee Exemple, academic year 2026-2027
Academic year: 2026-2027 (2026-09-06 to 2027-06-30)
Classes: 2 [C1=1AS ST 1, C2=1AS ST 2]
Subjects: 4 [MATH=Mathematiques, PHY=Sciences physiques, TECH=Technologie, ANG=Anglais]
Teachers: 4 [T1=M. Exemple (MATH, dailyMax=4), T2=Mme Exemple (PHY, dailyMax=none), T3=M. Exemple-Deux (TECH, dailyMax=3), T4=Mme Exemple-Deux (ANG, dailyMax=none)]
Rooms: 4 [R1=Salle 101 [classroom], R2=Labo 1 [lab], R3=Salle 102 [classroom], R4=Info 1 [computer_room]]
Time slots: 35 total, 34 enabled, 1 disabled [TS35 (Thursday P7)]
Teacher unavailabilities: 2 [T1@TS8, T1@TS15]
Teaching assignments: 8
Lesson occurrences: 20 {C1=10, C2=10}
Shared teachers across classes: T1 -> C1, C2; T2 -> C1, C2; T3 -> C1, C2; T4 -> C1, C2
Required room types per class: C1=[computer_room, lab]; C2=[computer_room, lab]
Solver settings (fictional placeholders): weights classGap=10, teacherGap=6, heavySubject=4, subjectSpread=3; weeklyWarningLimit=6; heavyThreshold=2.5; solveTimeLimitSeconds=120

Running Timefold smoke solve for 2 s (P0-1 placeholder only fills both variables; no Section 7.3 hard/soft rule is enforced until P0-2).

=== P0-1 smoke solve result (placeholder only; no Section 7.3 rules yet) ===
Score: 0hard/0medium/0soft
Measured wall time: 2169 ms
Placed (slot + room): 20 / 20; not fully placed: 0

Room legend: R1=Salle 101, R2=Labo 1, R3=Salle 102, R4=Info 1

Class C1 - 1AS ST 1 | home room R1 (Salle 101) | capacity 40
Day       | P1                                                                          | P2 | P3 | P4 | P5 | P6 | P7 |
----------+-----------------------------------------------------------------------------+----+----+----+----+----+----+
Sunday    | ANG@R1+ANG@R1+MATH@R1+MATH@R1+MATH@R1+MATH@R1+PHY@R1+PHY@R1+TECH@R1+TECH@R1 | -  | -  | -  | -  | -  | -  |
Monday    | -                                                                           | -  | -  | -  | -  | -  | -  |
Tuesday   | -                                                                           | -  | -  | -  | -  | -  | -  |
Wednesday | -                                                                           | -  | -  | -  | -  | -  | -  |
Thursday  | -                                                                           | -  | -  | -  | -  | -  | -  |
Unplaced: none

Class C2 - 1AS ST 2 | home room R3 (Salle 102) | capacity Unlimited
Day       | P1                                                                          | P2 | P3 | P4 | P5 | P6 | P7 |
----------+-----------------------------------------------------------------------------+----+----+----+----+----+----+
Sunday    | ANG@R1+ANG@R1+MATH@R1+MATH@R1+MATH@R1+MATH@R1+PHY@R1+PHY@R1+TECH@R1+TECH@R1 | -  | -  | -  | -  | -  | -  |
Monday    | -                                                                           | -  | -  | -  | -  | -  | -  |
Tuesday   | -                                                                           | -  | -  | -  | -  | -  | -  |
Wednesday | -                                                                           | -  | -  | -  | -  | -  | -  |
Thursday  | -                                                                           | -  | -  | -  | -  | -  | -  |
Unplaced: none
```

## Notes for P0-2

- Replace the two smoke-only constraints with H-01–H-08 and S-01–S-05.
- Use `forEachIncludingUnassigned` where unplaced/partially assigned lessons
  must be visible to constraints; Timefold's plain `forEach` skipped them.
- Required scenarios from the user: 4 classes, about 20 classes, a deliberately
  impossible case with stable unplaced reasons, and reported score and solving
  time within the 120 s target.
- No `backend/`, `frontend/`, database, migration or compose files were changed
  by P0-1.
