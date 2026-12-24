package com.smug.solverprototype.output;

import com.smug.solverprototype.dataset.FictionalDatasets;
import com.smug.solverprototype.domain.SchoolClass;
import com.smug.solverprototype.domain.TimetableSolution;
import com.smug.solverprototype.scoring.ScoreEvaluator;
import com.smug.solverprototype.support.TestFixtures;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HtmlReportExporterTest {

    private static final HtmlReportExporter.RunInfo RUN = new HtmlReportExporter.RunInfo(
            "scenario:test",
            1L,
            120,
            Duration.ofSeconds(120),
            "2026-12-24T12:00:00"
    );

    @Test
    void renderIncludesRequestedSummariesAndWeeklyGridsForEveryClassAndTeacher() {
        TimetableSolution solution = TestFixtures.dataset();
        TestFixtures.place(solution, "C1-MATH-1", "TS1", "R1"); // Sunday P1
        TestFixtures.place(solution, "C1-MATH-2", "TS3", "R1"); // Sunday P3 -> C1 gap P2
        TestFixtures.place(solution, "C2-MATH-1", "TS5", "R3"); // Sunday P5 -> T1 gap P2,P4
        TestFixtures.place(solution, "C2-MATH-2", "TS13", "R3"); // Monday P6

        ScoreEvaluator.ScoreReport report = ScoreEvaluator.evaluate(solution);
        solution.setScore(report.totalScore());

        List<ScoreEvaluator.ResourceGapDetail> classGaps = ScoreEvaluator.classGapDetails(solution);
        List<ScoreEvaluator.ResourceGapDetail> teacherGaps = ScoreEvaluator.teacherGapDetails(solution);
        List<ScoreEvaluator.RepeatedSubjectOccurrence> repeated = ScoreEvaluator.repeatedSubjectsInDay(solution);
        List<ScoreEvaluator.LateHeavyLesson> lateHeavy = ScoreEvaluator.lateHeavyLessons(solution);

        assertEquals(1, report.measures().classGaps());
        assertEquals(2, report.measures().teacherGaps());
        assertEquals(11, report.measures().heavyEarliness());
        assertEquals(1, report.measures().subjectSpreadRepeats());
        assertEquals(69, report.penalties().totalSoftPenalty());
        assertEquals(report.measures().classGaps(),
                classGaps.stream().mapToLong(ScoreEvaluator.ResourceGapDetail::gapCount).sum());
        assertEquals(report.penalties().classGapPenalty(),
                classGaps.stream().mapToLong(ScoreEvaluator.ResourceGapDetail::weightedPenalty).sum());
        assertEquals(report.measures().teacherGaps(),
                teacherGaps.stream().mapToLong(ScoreEvaluator.ResourceGapDetail::gapCount).sum());
        assertEquals(report.penalties().teacherGapPenalty(),
                teacherGaps.stream().mapToLong(ScoreEvaluator.ResourceGapDetail::weightedPenalty).sum());
        assertEquals(report.measures().subjectSpreadRepeats(),
                repeated.stream().mapToInt(ScoreEvaluator.RepeatedSubjectOccurrence::repeatCount).sum());
        assertEquals(report.penalties().subjectSpreadPenalty(),
                repeated.stream().mapToLong(ScoreEvaluator.RepeatedSubjectOccurrence::weightedPenalty).sum());
        assertEquals(report.measures().heavyEarliness(),
                lateHeavy.stream().mapToLong(ScoreEvaluator.LateHeavyLesson::earlinessPenaltyUnits).sum());
        assertEquals(report.penalties().heavySubjectPenalty(),
                lateHeavy.stream().mapToLong(ScoreEvaluator.LateHeavyLesson::weightedPenalty).sum());
        assertEquals(3, lateHeavy.size());

        String html = HtmlReportExporter.render(solution, report, RUN);

        assertTrue(html.startsWith("<!DOCTYPE html>"));
        assertTrue(html.contains("<meta charset=\"utf-8\">"));
        assertTrue(html.contains("(MATCH)"));
        assertTrue(html.contains("Class gaps"));
        assertTrue(html.contains("Teacher gaps"));
        assertTrue(html.contains("Repeated subjects in a day"));
        assertTrue(html.contains("Late heavy lessons"));
        assertTrue(html.contains("<strong>1</strong> gap periods"));
        assertTrue(html.contains("<strong>2</strong> gap periods"));
        assertTrue(html.contains("Sunday: P2"));
        assertTrue(html.contains("Sunday: P2, P4"));
        assertTrue(html.contains("<strong>3</strong> late heavy lessons"));
        assertTrue(html.contains("<strong>11</strong> earliness units"));

        String repeatedSection = between(html, "id=\"repeated-subjects\"", "id=\"late-heavy\"");
        assertTrue(repeatedSection.contains("C1-MATH-1, C1-MATH-2"));
        assertTrue(repeatedSection.contains("Sunday"));
        assertTrue(repeatedSection.contains(">2</td>"));
        assertTrue(repeatedSection.contains(">1</td>"));

        String lateSection = between(html, "id=\"late-heavy\"", "id=\"class-grids\"");
        assertTrue(lateSection.contains("C1-MATH-2"));
        assertTrue(lateSection.contains("C2-MATH-1"));
        assertTrue(lateSection.contains("C2-MATH-2"));
        assertFalse(lateSection.contains("C1-MATH-1"), "P1 heavy lessons are not late");
        assertTrue(lateSection.contains("P6"));
        assertTrue(lateSection.contains(">5</td>"));

        for (String classId : List.of("C1", "C2")) {
            assertTrue(html.contains("id=\"class-" + classId + "\""), "Missing class grid for " + classId);
        }
        for (String teacherId : List.of("T1", "T2", "T3", "T4")) {
            assertTrue(html.contains("id=\"teacher-" + teacherId + "\""), "Missing teacher grid for " + teacherId);
        }
        assertEquals(2 + 4, count(html, "<table class=\"grid\">"));
        assertTrue(html.contains("title=\"Lesson C1-MATH-1:"));
        assertTrue(html.contains("title=\"Lesson C2-MATH-2:"));
        assertTrue(html.contains("Sunday"));
        assertTrue(html.contains("Monday"));
        assertTrue(html.contains("Thursday"));
        assertTrue(html.contains("P7"));
        assertTrue(html.contains("08:00-09:00"));
        assertTrue(html.contains("class=\"gap\""));
        assertTrue(html.contains("class=\"disabled\""));
    }

    @Test
    void writeCreatesParentDirectoriesAndUtf8File(@TempDir Path tempDir) throws Exception {
        TimetableSolution solution = TestFixtures.dataset();
        TestFixtures.place(solution, "C1-MATH-1", "TS1", "R1");
        ScoreEvaluator.ScoreReport report = ScoreEvaluator.evaluate(solution);
        solution.setScore(report.totalScore());
        Path target = tempDir.resolve("nested/reports/export.html");

        HtmlReportExporter.write(target, solution, report, RUN);

        assertTrue(Files.exists(target));
        String written = Files.readString(target, StandardCharsets.UTF_8);
        assertEquals(HtmlReportExporter.render(solution, report, RUN), written);
        assertTrue(written.contains("id=\"class-C1\""));
        assertTrue(written.contains("id=\"teacher-T1\""));
    }

    @Test
    void twentyClassExportContainsGridsForAll20ClassesAnd38Teachers() {
        TimetableSolution solution = FictionalDatasets.twentyClass();
        ScoreEvaluator.ScoreReport report = ScoreEvaluator.evaluate(solution);
        HtmlReportExporter.RunInfo run = new HtmlReportExporter.RunInfo(
                "scenario:twenty-class", 1L, 120, Duration.ofSeconds(120), "2026-12-24T12:00:00");

        String html = HtmlReportExporter.render(solution, report, run);

        assertEquals(20, solution.getClasses().size());
        assertEquals(38, solution.getTeachers().size());
        for (SchoolClass schoolClass : solution.getClasses()) {
            assertTrue(html.contains("id=\"class-" + schoolClass.id() + "\""),
                    "Missing class grid for " + schoolClass.id());
        }
        for (var teacher : solution.getTeachers()) {
            assertTrue(html.contains("id=\"teacher-" + teacher.id() + "\""),
                    "Missing teacher grid for " + teacher.id());
        }
        assertEquals(20 + 38, count(html, "<table class=\"grid\">"));
        assertTrue(html.contains("Unplaced:"));
        assertTrue(html.contains("id=\"staffing\""));
        assertTrue(html.contains("id=\"weekly-load\""));
        assertTrue(html.contains("All subjects have enough teacher capacity within the weekly hard limit."));
        assertTrue(html.contains("Weekly teaching limit (hard, global)"));
        assertTrue(html.contains("Teacher weekly limit overrides (approved overtime)"));
        assertFalse(html.contains("H-09 VIOLATION"));
        assertTrue(html.contains("Weekly teaching limit (hard, global)</th><td>16</td>"));
    }

    @Test
    void renderReportsShortSubjectsAndMissingPeriodsForInsufficientStaffing() {
        TimetableSolution solution = TestFixtures.datasetWith(
                "\"weeklyHoursLimit\": 16", "\"weeklyHoursLimit\": 2");
        ScoreEvaluator.ScoreReport report = ScoreEvaluator.evaluate(solution);
        solution.setScore(report.totalScore());

        String html = HtmlReportExporter.render(solution, report, RUN);

        String staffingSection = between(html, "id=\"staffing\"", "id=\"weekly-load\"");
        assertTrue(staffingSection.contains("MATH"));
        assertTrue(staffingSection.contains(">6</span></td>"),
                "MATH is 8 required periods with 2-period capacity for T1: short by 6");
        assertTrue(staffingSection.contains(">2</span></td>"));
        assertTrue(staffingSection.contains("PHY"));
        assertTrue(staffingSection.contains("TECH"));
        assertTrue(staffingSection.contains("ANG"));
        assertFalse(staffingSection.contains("All subjects have enough teacher capacity"));
    }

    @Test
    void renderEscapesDynamicText() {
        TimetableSolution solution = TestFixtures.dataset();
        int index = -1;
        for (int i = 0; i < solution.getClasses().size(); i++) {
            if (solution.getClasses().get(i).id().equals("C1")) {
                index = i;
                break;
            }
        }
        assertTrue(index >= 0);
        SchoolClass original = solution.getClasses().get(index);
        String unsafeName = "<script>alert('x')</script> & \"name\"";
        solution.getClasses().set(index, new SchoolClass(
                original.id(), unsafeName, original.level(), original.stream(), original.homeRoom(), original.capacity()));
        ScoreEvaluator.ScoreReport report = ScoreEvaluator.evaluate(solution);
        solution.setScore(report.totalScore());

        String html = HtmlReportExporter.render(solution, report, RUN);

        assertFalse(html.contains("<script>alert"));
        assertTrue(html.contains("&lt;script&gt;alert(&#39;x&#39;)&lt;/script&gt; &amp; &quot;name&quot;"));
    }

    private static String between(String text, String startMarker, String endMarker) {
        int start = text.indexOf(startMarker);
        int end = text.indexOf(endMarker, start + startMarker.length());
        assertTrue(start >= 0, "Missing start marker " + startMarker);
        assertTrue(end > start, "Missing end marker " + endMarker);
        return text.substring(start, end);
    }

    private static int count(String text, String needle) {
        return text.split(java.util.regex.Pattern.quote(needle), -1).length - 1;
    }
}
