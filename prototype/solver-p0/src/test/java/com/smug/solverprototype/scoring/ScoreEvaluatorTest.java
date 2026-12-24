package com.smug.solverprototype.scoring;

import ai.timefold.solver.core.api.score.HardMediumSoftScore;
import com.smug.solverprototype.dataset.FictionalDatasets;
import com.smug.solverprototype.domain.SolverSettings;
import com.smug.solverprototype.domain.TimetableSolution;
import com.smug.solverprototype.support.TestFixtures;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScoreEvaluatorTest {

    @Test
    void softMeasuresAndPenaltiesMatchTimefoldForKnownGaps() {
        TimetableSolution solution = TestFixtures.dataset();
        TestFixtures.place(solution, "C1-MATH-1", "TS1", "R1"); // day 1, P1
        TestFixtures.place(solution, "C1-MATH-2", "TS3", "R1"); // day 1, P3

        ScoreEvaluator.ScoreReport report = ScoreEvaluator.evaluate(solution);

        assertTrue(report.hardValid());
        assertFalse(report.complete());
        assertEquals(20, report.totalLessons());
        assertEquals(2, report.placedLessons());
        assertEquals(18, report.unplacedLessons());
        assertEquals(0, report.validation().hardPenaltyUnits());

        assertEquals(new ScoreEvaluator.SoftMeasures(1, 1, 2, 1), report.measures());
        assertEquals(new ScoreEvaluator.ScoreBreakdown(10, 6, 8, 3, 27), report.penalties());
        assertEquals(HardMediumSoftScore.of(0, -18, -27), report.totalScore());
        assertTrue(ScoreEvaluator.teacherWeeklyLoads(solution).stream()
                .noneMatch(ScoreEvaluator.TeacherWeeklyLoad::violation));

        HardMediumSoftScore timefoldScore = TestFixtures.timefoldScore(solution);
        assertEquals(report.totalScore(), timefoldScore);
        assertEquals(report.totalScore(), solution.getScore());
    }

    @Test
    void gapsCountOnlyEmptyPeriodsStrictlyBetweenFirstAndLastLesson() {
        TimetableSolution solution = TestFixtures.dataset();
        TestFixtures.place(solution, "C1-MATH-1", "TS1", "R1"); // P1
        TestFixtures.place(solution, "C1-MATH-2", "TS7", "R1"); // P7

        ScoreEvaluator.ScoreReport report = ScoreEvaluator.evaluate(solution);

        // P2..P6 are empty (5 gaps); periods before P1 and after P7 do not exist.
        assertEquals(new ScoreEvaluator.SoftMeasures(5, 5, 6, 1), report.measures());
        assertEquals(new ScoreEvaluator.ScoreBreakdown(50, 30, 24, 3, 107), report.penalties());
        assertEquals(report.totalScore(), TestFixtures.timefoldScore(solution));
    }

    @Test
    void weightOverridesAreReadByBothEvaluatorAndTimefold() {
        record Profile(long classGap, long teacherGap, long heavy, long spread,
                       long expectedTotal) {
        }
        List<Profile> profiles = List.of(
                new Profile(10, 6, 4, 3, 27),
                new Profile(50, 10, 2, 1, 65),
                new Profile(1, 1, 20, 15, 57)
        );
        for (Profile profile : profiles) {
            TimetableSolution solution = TestFixtures.dataset();
            SolverSettings defaults = solution.getSolverSettings();
            solution.setSolverSettings(defaults.withWeights(
                    profile.classGap(),
                    profile.teacherGap(),
                    profile.heavy(),
                    profile.spread()
            ));
            TestFixtures.place(solution, "C1-MATH-1", "TS1", "R1");
            TestFixtures.place(solution, "C1-MATH-2", "TS3", "R1");

            ScoreEvaluator.ScoreReport report = ScoreEvaluator.evaluate(solution);

            assertEquals(new ScoreEvaluator.SoftMeasures(1, 1, 2, 1), report.measures());
            assertEquals(profile.expectedTotal(), report.penalties().totalSoftPenalty());
            assertEquals(HardMediumSoftScore.of(0, -18, -profile.expectedTotal()), report.totalScore());
            assertEquals(report.totalScore(), TestFixtures.timefoldScore(solution),
                    "Timefold must read overridden weights from the SolverSettings fact");
        }
    }

    @Test
    void weeklyLimitIsHardAndPenalizedOnlyStrictlyAboveTheEffectiveLimit() {
        TimetableSolution aboveLimit = TestFixtures.datasetWith(
                "\"weeklyHoursLimit\": 16", "\"weeklyHoursLimit\": 6");
        // 4 MATH periods on Sunday + 3 on Monday = 7 periods for T1 (limit 6, daily max 4).
        TestFixtures.place(aboveLimit, "C1-MATH-1", "TS1", "R1");
        TestFixtures.place(aboveLimit, "C1-MATH-2", "TS2", "R1");
        TestFixtures.place(aboveLimit, "C1-MATH-3", "TS3", "R1");
        TestFixtures.place(aboveLimit, "C1-MATH-4", "TS4", "R1");
        TestFixtures.place(aboveLimit, "C2-MATH-1", "TS9", "R3");
        TestFixtures.place(aboveLimit, "C2-MATH-2", "TS10", "R3");
        TestFixtures.place(aboveLimit, "C2-MATH-3", "TS11", "R3");

        ScoreEvaluator.ScoreReport report = ScoreEvaluator.evaluate(aboveLimit);

        assertFalse(report.hardValid());
        assertEquals(List.of("H-09"), report.validation().violations().stream()
                .map(v -> v.ruleId()).toList());
        assertEquals(1, report.validation().hardPenaltyUnits());
        assertEquals(-1, report.totalScore().hardScore());
        assertEquals(new ScoreEvaluator.SoftMeasures(0, 0, 12, 5), report.measures());
        assertEquals(new ScoreEvaluator.ScoreBreakdown(0, 0, 48, 15, 63), report.penalties());
        assertTrue(ScoreEvaluator.teacherWeeklyLoads(aboveLimit).stream()
                .anyMatch(load -> load.teacherId().equals("T1")
                        && load.placedPeriods() == 7
                        && load.effectiveLimit() == 6
                        && load.excess() == 1
                        && load.violation()));
        assertEquals(report.totalScore(), TestFixtures.timefoldScore(aboveLimit));

        TimetableSolution atLimit = TestFixtures.datasetWith(
                "\"weeklyHoursLimit\": 16", "\"weeklyHoursLimit\": 6");
        // Exactly 6 periods for T1: hard-valid, because the comparison is strict >.
        TestFixtures.place(atLimit, "C1-MATH-1", "TS1", "R1");
        TestFixtures.place(atLimit, "C1-MATH-2", "TS2", "R1");
        TestFixtures.place(atLimit, "C1-MATH-3", "TS3", "R1");
        TestFixtures.place(atLimit, "C1-MATH-4", "TS4", "R1");
        TestFixtures.place(atLimit, "C2-MATH-1", "TS9", "R3");
        TestFixtures.place(atLimit, "C2-MATH-2", "TS10", "R3");

        ScoreEvaluator.ScoreReport atLimitReport = ScoreEvaluator.evaluate(atLimit);

        assertTrue(atLimitReport.hardValid());
        assertTrue(atLimitReport.validation().violations().isEmpty());
        assertTrue(ScoreEvaluator.teacherWeeklyLoads(atLimit).stream()
                .noneMatch(ScoreEvaluator.TeacherWeeklyLoad::violation));
        assertEquals(atLimitReport.totalScore(), TestFixtures.timefoldScore(atLimit));

        TimetableSolution withOverride = TestFixtures.datasetWith(
                "\"subjectCode\": \"MATH\", \"dailyMaxHours\": 4, \"weeklyMaxHours\": null",
                "\"subjectCode\": \"MATH\", \"dailyMaxHours\": 4, \"weeklyMaxHours\": 7");
        withOverride.setSolverSettings(withOverride.getSolverSettings().withWeeklyHoursLimit(6));
        // The per-teacher approved overtime override (7) applies instead of global 6.
        TestFixtures.place(withOverride, "C1-MATH-1", "TS1", "R1");
        TestFixtures.place(withOverride, "C1-MATH-2", "TS2", "R1");
        TestFixtures.place(withOverride, "C1-MATH-3", "TS3", "R1");
        TestFixtures.place(withOverride, "C1-MATH-4", "TS4", "R1");
        TestFixtures.place(withOverride, "C2-MATH-1", "TS9", "R3");
        TestFixtures.place(withOverride, "C2-MATH-2", "TS10", "R3");
        TestFixtures.place(withOverride, "C2-MATH-3", "TS11", "R3");

        ScoreEvaluator.ScoreReport overrideReport = ScoreEvaluator.evaluate(withOverride);

        assertTrue(overrideReport.hardValid());
        assertTrue(ScoreEvaluator.teacherWeeklyLoads(withOverride).stream()
                .anyMatch(load -> load.teacherId().equals("T1")
                        && load.placedPeriods() == 7
                        && load.effectiveLimit() == 7
                        && load.override()
                        && !load.violation()));
        assertEquals(overrideReport.totalScore(), TestFixtures.timefoldScore(withOverride));
    }

    @Test
    void heavyThresholdIsStrictlyGreaterThanTheCoefficientThreshold() {
        TimetableSolution solution = FictionalDatasets.fourClass();
        // Technology coefficient is exactly 2.5 (not heavy); Physics is 3.0 (heavy).
        TestFixtures.place(solution, "C1-TECH-1", "TS4", "INFO1"); // P4, 2.5 -> 0
        TestFixtures.place(solution, "C2-PHY-1", "TS4", "LAB1");   // P4, 3.0 -> 3

        ScoreEvaluator.ScoreReport report = ScoreEvaluator.evaluate(solution);

        assertTrue(report.hardValid());
        assertEquals(3, report.measures().heavyEarliness());
        assertEquals(12, report.penalties().heavySubjectPenalty());
        assertEquals(report.totalScore(), TestFixtures.timefoldScore(solution));
    }

    @Test
    void hardViolationsMatchTimefoldForMultiLessonClashAndDailyExcess() {
        TimetableSolution solution = TestFixtures.dataset();
        // Three C1 lessons in TS1: H-02 contributes count - 1 = 2; teachers and rooms differ.
        TestFixtures.place(solution, "C1-MATH-1", "TS1", "R1");
        TestFixtures.place(solution, "C1-PHY-1", "TS1", "R2");
        TestFixtures.place(solution, "C1-TECH-1", "TS1", "R4");
        // Four more T1 periods on Sunday: 5 total, daily limit 4 -> H-08 contributes 1.
        TestFixtures.place(solution, "C1-MATH-2", "TS2", "R1");
        TestFixtures.place(solution, "C1-MATH-3", "TS3", "R1");
        TestFixtures.place(solution, "C1-MATH-4", "TS4", "R1");
        TestFixtures.place(solution, "C2-MATH-1", "TS5", "R3");

        ScoreEvaluator.ScoreReport report = ScoreEvaluator.evaluate(solution);

        assertFalse(report.hardValid());
        assertEquals(3, report.validation().hardPenaltyUnits());
        assertEquals(13, report.unplacedLessons());
        assertEquals(-3, report.totalScore().hardScore());
        assertEquals(-13, report.totalScore().mediumScore());
        assertEquals(report.totalScore(), TestFixtures.timefoldScore(solution));
    }

}
