package com.smug.solverprototype.solver;

import ai.timefold.solver.core.api.score.HardMediumSoftScore;
import com.smug.solverprototype.dataset.FictionalDatasets;
import com.smug.solverprototype.domain.Lesson;
import com.smug.solverprototype.domain.TimetableSolution;
import com.smug.solverprototype.scoring.ScoreEvaluator;
import com.smug.solverprototype.support.TestFixtures;
import com.smug.solverprototype.validation.UnplacedReasonAnalyzer;
import com.smug.solverprototype.validation.UnplacedReasonCode;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class P02SolveIntegrationTest {

    @Test
    void twoClassSolveIsCompleteHardValidAndScoreParity() {
        TimetableSolution problem = FictionalDatasets.byName(FictionalDatasets.TWO_CLASS);

        SolverRunner.SolveResult result = SolverRunner.solve(problem, Duration.ofSeconds(2), 1L);
        TimetableSolution solution = result.solution();
        ScoreEvaluator.ScoreReport report = ScoreEvaluator.evaluate(solution);

        assertTrue(report.hardValid());
        assertTrue(report.complete());
        assertEquals(20, report.placedLessons());
        assertEquals(0, report.unplacedLessons());
        assertEquals(0, solution.getScore().hardScore());
        assertEquals(0, solution.getScore().mediumScore());
        assertTrue(solution.getScore().softScore() < 0);
        assertEquals(solution.getScore(), report.totalScore());
        assertTrue(report.validation().violations().isEmpty());
        assertTrue(UnplacedReasonAnalyzer.analyze(solution).isEmpty());
        assertTrue(solution.getLessons().stream().allMatch(lesson -> lesson.getTimeSlot().enabled()));
        assertTrue(result.elapsed().toMillis() >= 1800,
                "The solver should honour the two-second budget, measured wall time was " + result.elapsed().toMillis());
    }

    @Test
    void fourClassHeavyLoadScenarioIsStructurallyHeavyAndFeasible() {
        TimetableSolution problem = FictionalDatasets.fourClass();

        assertEquals(4, problem.getClasses().size());
        assertEquals(120, problem.getLessons().size());
        assertEquals(Map.of("C1", 30L, "C2", 30L, "C3", 30L, "C4", 30L),
                problem.getLessons().stream().collect(Collectors.groupingBy(
                        lesson -> lesson.getSchoolClass().id(), Collectors.counting())));
        assertEquals(11, problem.getTeachers().size());
        assertEquals(1, problem.getRooms().stream().filter(room -> room.roomType().equals("lab")).count());
        assertEquals(1, problem.getRooms().stream().filter(room -> room.roomType().equals("computer_room")).count());
        assertEquals(34, problem.getEnabledTimeSlots().size());
        assertEquals(22, problem.getTeacherUnavailabilities().size());
        Map<String, Set<String>> classesByTeacher = problem.getLessons().stream()
                .collect(Collectors.groupingBy(
                        lesson -> lesson.getTeacher().id(),
                        Collectors.mapping(lesson -> lesson.getSchoolClass().id(), Collectors.toSet())));
        assertEquals(11, classesByTeacher.size());
        assertTrue(classesByTeacher.values().stream().allMatch(classes -> classes.size() >= 2),
                "Every teacher should be shared across multiple classes");

        SolverRunner.SolveResult result = SolverRunner.solve(problem, Duration.ofSeconds(5), 1L);
        TimetableSolution solution = result.solution();
        ScoreEvaluator.ScoreReport report = ScoreEvaluator.evaluate(solution);

        assertTrue(report.complete());
        assertTrue(report.hardValid());
        assertEquals(120, report.placedLessons());
        assertEquals(0, solution.getScore().hardScore());
        assertEquals(0, solution.getScore().mediumScore());
        assertEquals(solution.getScore(), report.totalScore());
        assertTrue(report.validation().violations().isEmpty());
        assertTrue(UnplacedReasonAnalyzer.analyze(solution).isEmpty());
        assertEquals(0, report.measures().classGaps());
        List<ScoreEvaluator.TeacherLoadWarning> warnings = report.warnings();
        assertEquals(3, warnings.size());
        assertEquals(List.of("T-ANG-1", "T-HIST-1", "T-SPORT-1"),
                warnings.stream().map(ScoreEvaluator.TeacherLoadWarning::teacherId).toList());
        assertTrue(warnings.stream().allMatch(warning ->
                warning.scheduledPeriods() == 16 && warning.limit() == 12 && warning.excess() == 4));
        assertEquals(12, report.measures().weeklyWarningExcessPeriods());
        assertTrue(report.penalties().weeklyWarningPenalty() > 0,
                "Weekly-limit warnings are soft-penalised but must not block a complete solution");
    }

    @Test
    void twentyClassHeavyLoadScenarioIsStructurallyHeavyAndFeasible() {
        TimetableSolution problem = FictionalDatasets.twentyClass();

        assertEquals(20, problem.getClasses().size());
        assertEquals(600, problem.getLessons().size());
        Map<String, Long> hoursPerClass = problem.getLessons().stream().collect(Collectors.groupingBy(
                lesson -> lesson.getSchoolClass().id(), Collectors.counting()));
        assertEquals(20, hoursPerClass.size());
        assertTrue(hoursPerClass.values().stream().allMatch(hours -> hours == 30L),
                "Every class should carry the 30-period fictional heavy load");
        assertEquals(30, problem.getTeachers().size());
        assertEquals(3, problem.getRooms().stream().filter(room -> room.roomType().equals("lab")).count());
        assertEquals(3, problem.getRooms().stream().filter(room -> room.roomType().equals("computer_room")).count());
        assertEquals(34, problem.getEnabledTimeSlots().size());
        assertEquals(60, problem.getTeacherUnavailabilities().size());
        Map<String, Set<String>> classesByTeacher = problem.getLessons().stream()
                .collect(Collectors.groupingBy(
                        lesson -> lesson.getTeacher().id(),
                        Collectors.mapping(lesson -> lesson.getSchoolClass().id(), Collectors.toSet())));
        assertEquals(30, classesByTeacher.size());
        assertTrue(classesByTeacher.values().stream().allMatch(classes -> classes.size() >= 3),
                "Every teacher should be shared across classes");

        SolverRunner.SolveResult result = SolverRunner.solve(problem, Duration.ofSeconds(20), 1L);
        TimetableSolution solution = result.solution();
        ScoreEvaluator.ScoreReport report = ScoreEvaluator.evaluate(solution);

        assertTrue(report.complete());
        assertTrue(report.hardValid());
        assertEquals(600, report.placedLessons());
        assertEquals(0, solution.getScore().hardScore());
        assertEquals(0, solution.getScore().mediumScore());
        assertEquals(solution.getScore(), report.totalScore());
        assertTrue(report.validation().violations().isEmpty());
        assertTrue(UnplacedReasonAnalyzer.analyze(solution).isEmpty());
        List<ScoreEvaluator.TeacherLoadWarning> warnings = report.warnings();
        assertEquals(2, warnings.size());
        assertEquals(List.of("T-MATH-1", "T-MATH-2"),
                warnings.stream().map(ScoreEvaluator.TeacherLoadWarning::teacherId).toList());
        assertTrue(warnings.stream().allMatch(warning ->
                warning.scheduledPeriods() == 24 && warning.limit() == 20 && warning.excess() == 4));
    }

    @Test
    void impossibleScenarioLeavesStableDailyLimitReasonsAcrossSeeds() {
        for (long seed : List.of(1L, 2L)) {
            TimetableSolution problem = FictionalDatasets.impossibleDailyLimit();

            SolverRunner.SolveResult result = SolverRunner.solve(problem, Duration.ofSeconds(3), seed);
            TimetableSolution solution = result.solution();
            ScoreEvaluator.ScoreReport report = ScoreEvaluator.evaluate(solution);
            List<UnplacedReasonAnalyzer.UnplacedLessonReason> reasons =
                    UnplacedReasonAnalyzer.analyze(solution);

            assertTrue(report.hardValid(), "seed " + seed + " must not violate H-08 to place more lessons");
            assertFalse(report.complete());
            assertEquals(20, report.totalLessons());
            assertEquals(17, report.placedLessons());
            assertEquals(3, report.unplacedLessons());
            assertEquals(0, solution.getScore().hardScore());
            assertEquals(-3, solution.getScore().mediumScore());
            assertEquals(solution.getScore(), report.totalScore());
            assertEquals(report.totalScore(), TestFixtures.timefoldScore(solution));
            assertEquals(3, reasons.size());
            assertEquals(reasons.stream().map(UnplacedReasonAnalyzer.UnplacedLessonReason::lessonId).sorted().toList(),
                    reasons.stream().map(UnplacedReasonAnalyzer.UnplacedLessonReason::lessonId).toList());
            assertEquals(reasons, UnplacedReasonAnalyzer.analyze(solution));
            for (UnplacedReasonAnalyzer.UnplacedLessonReason reason : reasons) {
                assertEquals(UnplacedReasonCode.DAILY_LIMIT, reason.code());
                assertEquals("MATH", reason.subjectCode());
                assertEquals("T-MATH-1", reason.teacherId());
                assertTrue(reason.context().contains("teacherDaysAtDailyLimit=5"), reason.context());
                Lesson lesson = TestFixtures.lesson(solution, reason.lessonId());
                assertNull(lesson.getTimeSlot());
                assertNull(lesson.getRoom());
                assertFalse(lesson.isPlaced());
            }
            Map<String, Long> placedMathByTeacher = solution.getLessons().stream()
                    .filter(Lesson::isPlaced)
                    .filter(lesson -> lesson.getTeacher().id().equals("T-MATH-1"))
                    .collect(Collectors.groupingBy(
                            lesson -> String.valueOf(lesson.getTimeSlot().dayNo()),
                            Collectors.counting()));
            assertEquals(5, placedMathByTeacher.size(), "seed " + seed + " should place one MATH on each day");
            assertTrue(placedMathByTeacher.values().stream().allMatch(count -> count == 1L));
        }
    }

    @Test
    void lockedLessonStaysPinnedDuringSolve() {
        TimetableSolution problem = TestFixtures.dataset();
        TestFixtures.lock(problem, "C1-MATH-1", "TS1", "R1");

        SolverRunner.SolveResult result = SolverRunner.solve(problem, Duration.ofSeconds(2), 1L);
        TimetableSolution solution = result.solution();
        Lesson locked = TestFixtures.lesson(solution, "C1-MATH-1");
        ScoreEvaluator.ScoreReport report = ScoreEvaluator.evaluate(solution);

        assertTrue(locked.isLocked());
        assertEquals("TS1", locked.getTimeSlot().id());
        assertEquals("R1", locked.getRoom().id());
        assertTrue(report.complete());
        assertTrue(report.hardValid());
        assertEquals(solution.getScore(), report.totalScore());
    }

    @Test
    void invalidLockedLessonIsKeptAndReportedByIndependentValidator() {
        TimetableSolution problem = TestFixtures.dataset();
        // T1 is unavailable at TS8: a locked invalid placement must not be moved,
        // and the independent validator must report it rather than trusting the solver.
        TestFixtures.lock(problem, "C1-MATH-1", "TS8", "R1");

        SolverRunner.SolveResult result = SolverRunner.solve(problem, Duration.ofSeconds(1), 1L);
        TimetableSolution solution = result.solution();
        Lesson locked = TestFixtures.lesson(solution, "C1-MATH-1");
        ScoreEvaluator.ScoreReport report = ScoreEvaluator.evaluate(solution);

        assertTrue(locked.isLocked());
        assertEquals("TS8", locked.getTimeSlot().id());
        assertEquals("R1", locked.getRoom().id());
        assertFalse(report.hardValid());
        assertTrue(report.validation().violations().stream()
                .anyMatch(violation -> violation.ruleId().equals("H-06")));
        assertEquals(solution.getScore(), report.totalScore());
        assertEquals(report.totalScore(), TestFixtures.timefoldScore(solution));
    }

    @Test
    void benchmarkRunnerCapturesFirstFeasibleTimeAndCheckpointScores() {
        TimetableSolution problem = FictionalDatasets.fourClass();
        List<Duration> checkpoints = List.of(
                Duration.ofMillis(500),
                Duration.ofMillis(2000),
                Duration.ofSeconds(4)
        );

        BenchmarkRunner.BenchmarkResult result =
                BenchmarkRunner.run(problem, Duration.ofSeconds(4), 1L, checkpoints);

        assertNotNull(result.finalSolution());
        assertTrue(result.firstInitializedMillis() >= 0);
        assertNotNull(result.firstHardValidMillis());
        assertNotNull(result.firstCompleteMillis(),
                "The 4-class scenario should reach a complete solution within four seconds");
        assertTrue(result.firstCompleteMillis() <= 4000);
        assertTrue(result.bestSolutionEvents() >= 1);
        assertEquals(3, result.checkpoints().size());

        BenchmarkRunner.CheckpointResult previous = null;
        for (int i = 0; i < checkpoints.size(); i++) {
            BenchmarkRunner.CheckpointResult checkpoint = result.checkpoints().get(i);
            assertEquals(checkpoints.get(i), checkpoint.target());
            assertNotNull(checkpoint.score(), "Expected an initialized best solution by " + checkpoint.target());
            assertNotNull(checkpoint.observedAtMillis());
            assertTrue(checkpoint.observedAtMillis() <= checkpoint.target().toMillis());
            if (previous != null) {
                assertTrue(isScoreAtLeastAsGood(checkpoint.score(), previous.score()),
                        "Best score must not worsen between checkpoints");
            }
            previous = checkpoint;
        }

        ScoreEvaluator.ScoreReport report = ScoreEvaluator.evaluate(result.finalSolution());
        assertTrue(report.complete());
        assertTrue(report.hardValid());
        assertEquals(result.finalScore(), report.totalScore());
        assertEquals(result.finalSolution().getScore(), result.finalScore());
    }

    private static boolean isScoreAtLeastAsGood(HardMediumSoftScore current, HardMediumSoftScore previous) {
        if (current.hardScore() != previous.hardScore()) {
            return current.hardScore() > previous.hardScore();
        }
        if (current.mediumScore() != previous.mediumScore()) {
            return current.mediumScore() > previous.mediumScore();
        }
        return current.softScore() >= previous.softScore();
    }
}
