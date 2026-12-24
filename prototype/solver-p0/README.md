# Solver P0 prototype (throwaway)

Standalone, throwaway Timefold Solver prototype for roadmap task **P0-1**. It is
deliberately independent of `backend/` and `frontend/`: nothing in the main
application depends on this module, and the prototype does not touch the database
or `V1__init.sql`.

> **Scope: P0-1 only.** This module loads a small fictional dataset, expands it
> into lesson occurrences, starts Timefold and returns a solution. It does **not**
> implement the Section 7.3 timetabling rules yet. Hard constraints H-01–H-08,
> soft rules S-01–S-05, weights, partial-solution reasons and benchmarking are
> **P0-2**. The P0 exit gate (decision lock) is **P0-3**.

## Versions and toolchain

| Item | Version |
|---|---|
| Java runtime used | Oracle JDK 25 LTS (25+37-LTS-3491) |
| Java compile target | 21 (`maven.compiler.release=21`) |
| Maven | 3.9.12 |
| Timefold Solver | 2.9.0 (latest stable release on Maven Central; 2.10.0-rc-1 is a pre-release and is not used) |
| Jackson databind | 2.23.1 |
| JUnit Jupiter | 5.14.5 |
| SLF4J Simple | 2.0.20 |

The prototype compiles for Java 21 to match the backend target while running on
the installed JDK 25.

## Run

From the repository root:

```powershell
# Unit and smoke tests
mvn -f prototype/solver-p0/pom.xml test

# Default 2-second smoke solve, classpath dataset
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--seconds 2"

# Custom dataset and time limit (1-120 seconds)
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--dataset path/to/dataset.json --seconds 5"

# Usage
mvn -f prototype/solver-p0/pom.xml compile exec:java "-Dexec.args=--help"
```

On PowerShell, keep `"-Dexec.args=..."` as one quoted argument.

## Fictional dataset

`src/main/resources/dataset.json` is based on the fictional example in
`docs/design.md` Section 11 (Lycée Exemple, academic year 2026–2027). Its note
field states that all names, dates, coefficients, weekly hours, weights and
thresholds are illustrative placeholders — not official school data, recommended
defaults or school rules.

| Input | Contents |
|---|---|
| Academic year | 2026-2027, 2026-09-06 to 2027-06-30 |
| Classes | 2: `C1` (1AS ST 1, home room `R1`, capacity 40), `C2` (1AS ST 2, home room `R3`, capacity unlimited) |
| Subjects | 4: `MATH`, `PHY`, `TECH`, `ANG` |
| Curriculum (both classes) | `MATH` 4 h coeff. 3.0 (no special room), `PHY` 2 h coeff. 2.0 (`lab`), `TECH` 2 h coeff. 1.0 (`computer_room`), `ANG` 2 h coeff. 1.0 (no special room) = 10 periods per class |
| Lesson occurrences | 20 total: 10 for `C1`, 10 for `C2` |
| Teachers | 4: `T1` MATH (daily max 4), `T2` PHY (no limit), `T3` TECH (daily max 3), `T4` ANG (no limit) |
| Unavailability | `T1` unavailable `TS8` (Monday P1) and `TS15` (Tuesday P1) |
| Rooms | 4: `R1`/`R3` classroom, `R2` lab, `R4` computer_room |
| Time slots | 35 (Sunday–Thursday × 7 periods); 34 enabled, `TS35` (Thursday P7) disabled |
| Teaching assignments | 8 active class-subject assignments |
| Solver settings (placeholders) | weights classGap 10, teacherGap 6, heavySubject 4, subjectSpread 3; weekly warning limit 6; heavy coefficient threshold 2.5; solve time limit 120 s |

**Clash-enabling overlap:** all four teachers teach both classes, and both
classes require the single lab `R2`. The classes also share `R4` (computer room)
and compete for rooms/time slots. This is deliberate so P0-2 can exercise real
class, teacher and room clashes.

## Model

- Fixed facts: `AcademicYear`, `SchoolClass`, `Subject`, `Teacher`,
  `TeacherUnavailability`, `Room`, `TimeSlot`, `TeachingAssignment`,
  `SolverSettings`.
- Planning entity: `Lesson` — one required period occurrence. It carries class,
  subject, teacher, coefficient, occurrence index and required room type; home
  room is read from its class. Its planning variables are `timeSlot` and `room`,
  each with `allowsUnassigned = true`.
- Planning solution: `TimetableSolution` — problem facts, the lesson list and a
  `HardMediumSoftScore`. Its `timeSlotRange` value range exposes only enabled
  slots; all 35 slots remain as facts so later rules can inspect disabled ones.
- `DatasetLoader` validates references and uniqueness, then expands curriculum ×
  weekly hours into lesson occurrences. It validates dataset integrity only; it
  does not apply Section 7.3 rules.

## What the smoke solve actually does

`PrototypeConstraintProvider` contains **two smoke-only placeholder constraints**
that penalise a lesson with no time slot or no room by `1soft`. They exist only
to make Timefold's construction heuristic fill both planning variables so the
CLI can print a grid. They are **not school rules**, are not H-01–H-08 or
S-01–S-05, and must be replaced in P0-2.

Consequences of having no real rules:

- The smoke solve scores `0hard/0medium/0soft` once all variables are filled.
- With no clash/room/availability objective, every lesson is assigned to the
  first value of each range (`TS1`, `R1`). The printed grids therefore show all
  lessons packed into Sunday P1 / R1. This is expected and proves the toolchain
  boots; it is **not** a feasible or meaningful timetable.
- Timefold 2.9.0's `forEach(Lesson.class)` did not include lessons with a
  partially unassigned variable during construction; the placeholder uses
  `forEachIncludingUnassigned(Lesson.class)`. P0-2 must keep this in mind when
  scoring unplaced lessons and explaining partial solutions.

## P0-1 result and P0-2 boundary

See [`REPORT.md`](REPORT.md) for the recorded test run, versions and grid output.

Next, **P0-2** must add and test:

1. Hard constraints H-01–H-08 (enabled slots, class/teacher/room clashes,
   availability, room type/home room, daily limit) and soft rules S-01–S-05 with
   configurable weights.
2. A satisfiable instance with **4 classes**, then a larger instance with
   **about 20 classes**, a deliberately **impossible** instance with unplaced
   reasons, and a report of **score and solving time** against the 120 s target.
3. Weight experiments and the remaining P0 prototype report items; P0-3 then
   reviews and locks the model.
