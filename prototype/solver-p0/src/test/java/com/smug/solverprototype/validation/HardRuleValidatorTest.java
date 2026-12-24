package com.smug.solverprototype.validation;

import com.smug.solverprototype.dataset.FictionalDatasets;
import com.smug.solverprototype.domain.Lesson;
import com.smug.solverprototype.domain.TimetableSolution;
import com.smug.solverprototype.support.TestFixtures;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HardRuleValidatorTest {

    @Test
    void validManualPlacementsPassAndRemainingLessonsAreUnplaced() {
        TimetableSolution solution = TestFixtures.dataset();
        TestFixtures.place(solution, "C1-MATH-1", "TS1", "R1");
        TestFixtures.place(solution, "C1-PHY-1", "TS2", "R2");

        HardRuleValidator.ValidationResult result = HardRuleValidator.validate(solution);

        assertEquals(0, result.hardPenaltyUnits());
        assertTrue(result.hardValid());
        assertFalse(result.complete());
        assertEquals(20, result.totalLessons());
        assertEquals(2, result.placedLessons());
        assertEquals(18, result.unplacedLessons());
        assertEquals(18, result.unplacedLessonIds().size());
        assertTrue(result.unplacedLessonIds().stream().noneMatch(id -> id.equals("C1-MATH-1")));
        assertEquals(result.unplacedLessonIds().stream().sorted().toList(), result.unplacedLessonIds());
        assertTrue(result.violations().isEmpty());
    }

    @Test
    void h01DetectsPartialPlacementsInBothDirections() {
        TimetableSolution solution = TestFixtures.dataset();
        TestFixtures.partialSlotOnly(solution, "C1-MATH-1", "TS1");
        TestFixtures.partialRoomOnly(solution, "C2-MATH-1", "R3");

        HardRuleValidator.ValidationResult result = HardRuleValidator.validate(solution);

        assertEquals(List.of("H-01", "H-01"), result.violations().stream().map(HardRuleValidator.Violation::ruleId).toList());
        assertEquals(2, result.hardPenaltyUnits());
        assertFalse(result.hardValid());
        assertEquals(0, result.placedLessons());
        assertEquals(20, result.unplacedLessons());
        assertTrue(result.violations().stream().allMatch(v -> v.penaltyUnits() == 1));
        assertTrue(solution.getLessons().stream().noneMatch(Lesson::isPlaced));
    }

    @Test
    void h02DetectsClassClash() {
        TimetableSolution solution = TestFixtures.dataset();
        TestFixtures.place(solution, "C1-MATH-1", "TS1", "R1");
        TestFixtures.place(solution, "C1-PHY-1", "TS1", "R2");

        HardRuleValidator.ValidationResult result = HardRuleValidator.validate(solution);

        assertEquals(List.of("H-02"), ruleIds(result));
        assertEquals(1, result.hardPenaltyUnits());
    }

    @Test
    void h03DetectsTeacherClash() {
        TimetableSolution solution = TestFixtures.dataset();
        TestFixtures.place(solution, "C1-MATH-1", "TS1", "R1");
        TestFixtures.place(solution, "C2-MATH-1", "TS1", "R3");

        HardRuleValidator.ValidationResult result = HardRuleValidator.validate(solution);

        assertEquals(List.of("H-03"), ruleIds(result));
        assertEquals(1, result.hardPenaltyUnits());
    }

    @Test
    void h04DetectsRoomClash() {
        TimetableSolution solution = FictionalDatasets.fourClass();
        TestFixtures.place(solution, "C1-PHY-1", "TS1", "LAB1");
        TestFixtures.place(solution, "C2-PHY-1", "TS1", "LAB1");

        HardRuleValidator.ValidationResult result = HardRuleValidator.validate(solution);

        assertEquals(List.of("H-04"), ruleIds(result));
        assertEquals(1, result.hardPenaltyUnits());
    }

    @Test
    void h05RejectsDisabledTimeSlot() {
        TimetableSolution solution = TestFixtures.dataset();
        TestFixtures.place(solution, "C1-MATH-1", "TS35", "R1");

        HardRuleValidator.ValidationResult result = HardRuleValidator.validate(solution);

        assertEquals(List.of("H-05"), ruleIds(result));
        assertEquals(1, result.hardPenaltyUnits());
    }

    @Test
    void h06RejectsTeacherUnavailability() {
        TimetableSolution solution = TestFixtures.dataset();
        TestFixtures.place(solution, "C1-MATH-1", "TS8", "R1");

        HardRuleValidator.ValidationResult result = HardRuleValidator.validate(solution);

        assertEquals(List.of("H-06"), ruleIds(result));
        assertEquals(1, result.hardPenaltyUnits());
    }

    @Test
    void h07RequiresMatchingRoomType() {
        TimetableSolution solution = TestFixtures.dataset();
        TestFixtures.place(solution, "C1-PHY-1", "TS1", "R1");

        HardRuleValidator.ValidationResult result = HardRuleValidator.validate(solution);

        assertEquals(List.of("H-07"), ruleIds(result));
        assertEquals(1, result.hardPenaltyUnits());
    }

    @Test
    void h07RequiresHomeRoomWhenNoRoomTypeIsRequired() {
        TimetableSolution solution = TestFixtures.dataset();
        TestFixtures.place(solution, "C1-MATH-1", "TS1", "R2");

        HardRuleValidator.ValidationResult result = HardRuleValidator.validate(solution);

        assertEquals(List.of("H-07"), ruleIds(result));
        assertEquals(1, result.hardPenaltyUnits());
    }

    @Test
    void h08RejectsTeacherDailyLimitExcess() {
        TimetableSolution solution = TestFixtures.dataset();
        TestFixtures.place(solution, "C1-MATH-1", "TS1", "R1");
        TestFixtures.place(solution, "C1-MATH-2", "TS2", "R1");
        TestFixtures.place(solution, "C1-MATH-3", "TS3", "R1");
        TestFixtures.place(solution, "C1-MATH-4", "TS4", "R1");
        TestFixtures.place(solution, "C2-MATH-1", "TS5", "R3");

        HardRuleValidator.ValidationResult result = HardRuleValidator.validate(solution);

        assertEquals(List.of("H-08"), ruleIds(result));
        assertEquals(1, result.hardPenaltyUnits());
    }

    @Test
    void h08PenaltyScalesWithExcessOverTheLimit() {
        TimetableSolution solution = TestFixtures.dataset();
        TestFixtures.place(solution, "C1-MATH-1", "TS1", "R1");
        TestFixtures.place(solution, "C1-MATH-2", "TS2", "R1");
        TestFixtures.place(solution, "C1-MATH-3", "TS3", "R1");
        TestFixtures.place(solution, "C1-MATH-4", "TS4", "R1");
        TestFixtures.place(solution, "C2-MATH-1", "TS5", "R3");
        TestFixtures.place(solution, "C2-MATH-2", "TS6", "R3");

        HardRuleValidator.ValidationResult result = HardRuleValidator.validate(solution);

        assertEquals(List.of("H-08"), ruleIds(result));
        assertEquals(2, result.hardPenaltyUnits());
    }

    @Test
    void h09RejectsTeacherWeeklyLimitExcessAndScalesWithExcess() {
        TimetableSolution solution = TestFixtures.datasetWith(
                "\"weeklyHoursLimit\": 16", "\"weeklyHoursLimit\": 4");
        // 4 T1 periods on Sunday + 1 on Monday = 5 periods (daily max 4 is respected).
        TestFixtures.place(solution, "C1-MATH-1", "TS1", "R1");
        TestFixtures.place(solution, "C1-MATH-2", "TS2", "R1");
        TestFixtures.place(solution, "C1-MATH-3", "TS3", "R1");
        TestFixtures.place(solution, "C1-MATH-4", "TS4", "R1");
        TestFixtures.place(solution, "C2-MATH-1", "TS9", "R3");

        HardRuleValidator.ValidationResult result = HardRuleValidator.validate(solution);

        assertEquals(List.of("H-09"), ruleIds(result));
        assertEquals(1, result.hardPenaltyUnits());
        HardRuleValidator.Violation violation = result.violations().get(0);
        assertTrue(violation.message().contains("T1"));
        assertTrue(violation.message().contains("5 placed periods"));
        assertTrue(violation.message().contains("weekly limit 4"));
        assertEquals(List.of("C1-MATH-1", "C1-MATH-2", "C1-MATH-3", "C1-MATH-4", "C2-MATH-1"),
                violation.lessonIds());

        TimetableSolution twoExcess = TestFixtures.datasetWith(
                "\"weeklyHoursLimit\": 16", "\"weeklyHoursLimit\": 4");
        TestFixtures.place(twoExcess, "C1-MATH-1", "TS1", "R1");
        TestFixtures.place(twoExcess, "C1-MATH-2", "TS2", "R1");
        TestFixtures.place(twoExcess, "C1-MATH-3", "TS3", "R1");
        TestFixtures.place(twoExcess, "C1-MATH-4", "TS4", "R1");
        TestFixtures.place(twoExcess, "C2-MATH-1", "TS9", "R3");
        TestFixtures.place(twoExcess, "C2-MATH-2", "TS10", "R3");
        TestFixtures.place(twoExcess, "C2-MATH-3", "TS11", "R3");

        HardRuleValidator.ValidationResult twoExcessResult = HardRuleValidator.validate(twoExcess);

        assertEquals(List.of("H-09"), ruleIds(twoExcessResult));
        assertEquals(3, twoExcessResult.hardPenaltyUnits());
    }

    @Test
    void h09IsHardValidAtTheLimitAndUsesPerTeacherOverride() {
        TimetableSolution atLimit = TestFixtures.datasetWith(
                "\"weeklyHoursLimit\": 16", "\"weeklyHoursLimit\": 4");
        TestFixtures.place(atLimit, "C1-MATH-1", "TS1", "R1");
        TestFixtures.place(atLimit, "C1-MATH-2", "TS2", "R1");
        TestFixtures.place(atLimit, "C1-MATH-3", "TS3", "R1");
        TestFixtures.place(atLimit, "C1-MATH-4", "TS4", "R1");

        HardRuleValidator.ValidationResult atLimitResult = HardRuleValidator.validate(atLimit);

        assertTrue(atLimitResult.hardValid());
        assertTrue(atLimitResult.violations().isEmpty());

        // Approved overtime override: T1 may teach 6 periods even though global limit is 4.
        TimetableSolution override = TestFixtures.datasetWith(
                "\"subjectCode\": \"MATH\", \"dailyMaxHours\": 4, \"weeklyMaxHours\": null",
                "\"subjectCode\": \"MATH\", \"dailyMaxHours\": 4, \"weeklyMaxHours\": 6");
        override.setSolverSettings(override.getSolverSettings().withWeeklyHoursLimit(4));
        TestFixtures.place(override, "C1-MATH-1", "TS1", "R1");
        TestFixtures.place(override, "C1-MATH-2", "TS2", "R1");
        TestFixtures.place(override, "C1-MATH-3", "TS3", "R1");
        TestFixtures.place(override, "C1-MATH-4", "TS4", "R1");
        TestFixtures.place(override, "C2-MATH-1", "TS9", "R3");
        TestFixtures.place(override, "C2-MATH-2", "TS10", "R3");

        HardRuleValidator.ValidationResult overrideResult = HardRuleValidator.validate(override);

        assertTrue(overrideResult.hardValid());
        assertTrue(overrideResult.violations().isEmpty());
    }

    private static List<String> ruleIds(HardRuleValidator.ValidationResult result) {
        return result.violations().stream().map(HardRuleValidator.Violation::ruleId).toList();
    }
}
