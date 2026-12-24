package com.smug.solverprototype.validation;

import com.smug.solverprototype.dataset.FictionalDatasets;
import com.smug.solverprototype.domain.TimetableSolution;
import com.smug.solverprototype.support.TestFixtures;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StaffingShortageAnalyzerTest {

    @Test
    void fictionalScenariosHaveEnoughStaffForEverySubjectWithinThe16PeriodLimit() {
        assertTrue(StaffingShortageAnalyzer.analyze(FictionalDatasets.fourClass()).isEmpty());
        assertTrue(StaffingShortageAnalyzer.analyze(FictionalDatasets.twentyClass()).isEmpty());
        assertTrue(StaffingShortageAnalyzer.analyze(TestFixtures.dataset()).isEmpty());
    }

    @Test
    void reportsShortSubjectAndMissingPeriodsWhenWeeklyLimitIsInsufficient() {
        TimetableSolution solution = TestFixtures.datasetWith(
                "\"weeklyHoursLimit\": 16", "\"weeklyHoursLimit\": 2");

        List<StaffingShortageAnalyzer.SubjectShortage> shortages =
                StaffingShortageAnalyzer.analyze(solution);
        Map<String, StaffingShortageAnalyzer.SubjectShortage> byCode = shortages.stream()
                .collect(Collectors.toMap(StaffingShortageAnalyzer.SubjectShortage::subjectCode, s -> s));

        assertEquals(List.of("ANG", "MATH", "PHY", "TECH"),
                shortages.stream().map(StaffingShortageAnalyzer.SubjectShortage::subjectCode).toList());
        assertEquals(6, byCode.get("MATH").shortagePeriods());
        assertEquals(8, byCode.get("MATH").requiredPeriods());
        assertEquals(2, byCode.get("MATH").teacherCapacityPeriods());
        assertEquals(1, byCode.get("MATH").teachersOverLimit());
        assertEquals(2, byCode.get("PHY").shortagePeriods());
        assertEquals(2, byCode.get("TECH").shortagePeriods());
        assertEquals(2, byCode.get("ANG").shortagePeriods());
    }

    @Test
    void perTeacherApprovedOvertimeOverrideCountsTowardSubjectCapacity() {
        TimetableSolution solution = TestFixtures.datasetWith(
                "\"subjectCode\": \"MATH\", \"dailyMaxHours\": 4, \"weeklyMaxHours\": null",
                "\"subjectCode\": \"MATH\", \"dailyMaxHours\": 4, \"weeklyMaxHours\": 8");
        solution.setSolverSettings(solution.getSolverSettings().withWeeklyHoursLimit(2));

        List<StaffingShortageAnalyzer.SubjectShortage> shortages =
                StaffingShortageAnalyzer.analyze(solution);

        assertTrue(shortages.stream().noneMatch(s -> s.subjectCode().equals("MATH")),
                "T1's approved override of 8 periods covers all 8 MATH periods");
        assertEquals(List.of("ANG", "PHY", "TECH"),
                shortages.stream().map(StaffingShortageAnalyzer.SubjectShortage::subjectCode).toList());
        assertTrue(shortages.stream().allMatch(s -> s.shortagePeriods() == 2));
    }

    @Test
    void reportsShortageProportionallyForTwentyClassScenarioAtLowerLimit() {
        TimetableSolution solution = FictionalDatasets.twentyClass();
        solution.setSolverSettings(solution.getSolverSettings().withWeeklyHoursLimit(8));

        Map<String, StaffingShortageAnalyzer.SubjectShortage> byCode =
                StaffingShortageAnalyzer.analyze(solution).stream()
                        .collect(Collectors.toMap(StaffingShortageAnalyzer.SubjectShortage::subjectCode, s -> s));

        assertEquals(40, byCode.get("MATH").shortagePeriods());
        assertEquals(120, byCode.get("MATH").requiredPeriods());
        assertEquals(80, byCode.get("MATH").teacherCapacityPeriods());
        assertEquals(10, byCode.get("MATH").teachersOverLimit());
        assertEquals(40, byCode.get("PHY").shortagePeriods());
        assertEquals(40, byCode.get("TECH").shortagePeriods());
        assertEquals(40, byCode.get("ANG").shortagePeriods());
        assertEquals(40, byCode.get("HIST").shortagePeriods());
        assertEquals(40, byCode.get("ARTS").shortagePeriods());
        assertEquals(16, byCode.get("SPORT").shortagePeriods());
        assertEquals(40, byCode.get("SPORT").requiredPeriods());
        assertEquals(24, byCode.get("SPORT").teacherCapacityPeriods());
    }
}
