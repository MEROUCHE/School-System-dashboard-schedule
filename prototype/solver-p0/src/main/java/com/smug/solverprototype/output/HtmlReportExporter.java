package com.smug.solverprototype.output;

import com.smug.solverprototype.domain.Lesson;
import com.smug.solverprototype.domain.SchoolClass;
import com.smug.solverprototype.domain.SolverSettings;
import com.smug.solverprototype.domain.Teacher;
import com.smug.solverprototype.domain.TimeSlot;
import com.smug.solverprototype.domain.TimetableSolution;
import com.smug.solverprototype.scoring.ScoreEvaluator;
import com.smug.solverprototype.validation.StaffingShortageAnalyzer;
import com.smug.solverprototype.validation.UnplacedReasonAnalyzer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Renders a self-contained, readable HTML report for a P0-2 prototype result.
 *
 * <p>The report contains the run/score summary, a summary and detail for class
 * gaps, teacher gaps, repeated subjects in a day and late heavy lessons, plus a
 * weekly grid for every class and every teacher. All dynamic text is HTML
 * escaped and all styling is inline; no external assets are loaded.
 */
public final class HtmlReportExporter {

    private HtmlReportExporter() {
    }

    /** Run metadata supplied by the CLI or a test. */
    public record RunInfo(
            String datasetLabel,
            long seed,
            int solveBudgetSeconds,
            Duration wallElapsed,
            String generatedAt
    ) {
    }

    public static void write(
            Path target,
            TimetableSolution solution,
            ScoreEvaluator.ScoreReport report,
            RunInfo run
    ) {
        try {
            Path absolute = target.toAbsolutePath();
            Path parent = absolute.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(absolute, render(solution, report, run), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to write HTML report to " + target, e);
        }
    }

    public static String render(
            TimetableSolution solution,
            ScoreEvaluator.ScoreReport report,
            RunInfo run
    ) {
        GridLayout layout = GridLayout.from(solution);
        List<ScoreEvaluator.ResourceGapDetail> classGaps = ScoreEvaluator.classGapDetails(solution);
        List<ScoreEvaluator.ResourceGapDetail> teacherGaps = ScoreEvaluator.teacherGapDetails(solution);
        List<ScoreEvaluator.RepeatedSubjectOccurrence> repeated = ScoreEvaluator.repeatedSubjectsInDay(solution);
        List<ScoreEvaluator.LateHeavyLesson> lateHeavy = ScoreEvaluator.lateHeavyLessons(solution);
        List<ScoreEvaluator.TeacherWeeklyLoad> weeklyLoads = ScoreEvaluator.teacherWeeklyLoads(solution);
        List<StaffingShortageAnalyzer.SubjectShortage> shortages = StaffingShortageAnalyzer.analyze(solution);
        List<UnplacedReasonAnalyzer.UnplacedLessonReason> unplacedReasons =
                UnplacedReasonAnalyzer.analyze(solution);

        Map<String, Set<String>> classGapCells = gapCells(classGaps);
        Map<String, Set<String>> teacherGapCells = gapCells(teacherGaps);
        Map<String, ScoreEvaluator.ResourceGapDetail> classGapById = classGaps.stream()
                .collect(Collectors.toMap(ScoreEvaluator.ResourceGapDetail::resourceId, detail -> detail));
        Map<String, ScoreEvaluator.ResourceGapDetail> teacherGapById = teacherGaps.stream()
                .collect(Collectors.toMap(ScoreEvaluator.ResourceGapDetail::resourceId, detail -> detail));
        Map<String, ScoreEvaluator.TeacherWeeklyLoad> weeklyLoadByTeacher = weeklyLoads.stream()
                .collect(Collectors.toMap(ScoreEvaluator.TeacherWeeklyLoad::teacherId, load -> load));

        StringBuilder sb = new StringBuilder(262_144);
        appendDocumentStart(sb, solution);
        appendHeader(sb, solution, report, run);
        appendNavigation(sb);
        appendRunSummary(sb, solution, report, run);
        appendScoreSummary(sb, report, repeated.size(), lateHeavy.size());
        appendStaffing(sb, shortages);
        appendWeeklyLoad(sb, weeklyLoads);
        appendUnplacedReasons(sb, unplacedReasons);
        appendIndex(sb, solution);
        appendClassGaps(sb, classGaps, report);
        appendTeacherGaps(sb, teacherGaps, report);
        appendRepeatedSubjects(sb, repeated, report);
        appendLateHeavy(sb, layout, lateHeavy, report, solution.getSolverSettings());
        appendGrids(
                sb,
                solution,
                report,
                layout,
                classGapCells,
                teacherGapCells,
                classGapById,
                teacherGapById,
                weeklyLoadByTeacher
        );
        sb.append("</body>\n</html>\n");
        return sb.toString();
    }

    private static void appendDocumentStart(StringBuilder sb, TimetableSolution solution) {
        sb.append("<!DOCTYPE html>\n")
                .append("<html lang=\"en\">\n<head>\n")
                .append("<meta charset=\"utf-8\">\n")
                .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
                .append("<title>P0-2 timetable export - ")
                .append(escape(solution.getScenario()))
                .append("</title>\n")
                .append("<style>\n")
                .append(CSS)
                .append("</style>\n")
                .append("</head>\n<body>\n");
    }

    private static void appendHeader(
            StringBuilder sb,
            TimetableSolution solution,
            ScoreEvaluator.ScoreReport report,
            RunInfo run
    ) {
        String timefoldScore = solution.getScore() == null ? "not scored" : solution.getScore().toString();
        String evaluatorScore = report.totalScore().toString();
        boolean match = solution.getScore() != null && solution.getScore().equals(report.totalScore());
        sb.append("<header class=\"hero\">\n")
                .append("<p class=\"eyebrow\">P0-2 prototype &middot; fictional experiment data only</p>\n")
                .append("<h1>Weekly timetable export</h1>\n")
                .append("<p class=\"subtitle\">")
                .append(escape(solution.getScenario()))
                .append(" &middot; dataset ")
                .append(escape(run.datasetLabel()))
                .append(" &middot; seed ")
                .append(run.seed())
                .append(" &middot; ")
                .append(run.solveBudgetSeconds())
                .append(" s solve budget</p>\n")
                .append("<div class=\"cards\">\n");
        appendCard(sb, "Timefold score", timefoldScore, "mono");
        appendCard(sb, "Independent evaluator", evaluatorScore + (match ? " (MATCH)" : " (MISMATCH)"), "mono");
        appendCard(sb, "Hard rules H-01..H-09", report.hardValid() ? "PASS" : "FAIL",
                report.hardValid() ? "ok" : "bad");
        appendCard(sb, "Placed lessons", report.placedLessons() + " / " + report.totalLessons(), "mono");
        appendCard(sb, "Complete", report.complete() ? "yes" : "no", report.complete() ? "ok" : "bad");
        appendCard(sb, "Measured wall time", run.wallElapsed().toMillis() + " ms", "mono");
        sb.append("</div>\n")
                .append("<p class=\"disclaimer\">Weights, thresholds, hours and limits shown in this report are fictional ")
                .append("prototype placeholders for P0-3 review, not school rules or recommended defaults.</p>\n")
                .append("</header>\n");
    }

    private static void appendCard(StringBuilder sb, String label, String value, String extraClass) {
        sb.append("<div class=\"card\"><span class=\"card-label\">")
                .append(escape(label))
                .append("</span><span class=\"card-value ")
                .append(extraClass)
                .append("\">")
                .append(escape(value))
                .append("</span></div>\n");
    }

    private static void appendNavigation(StringBuilder sb) {
        sb.append("<nav class=\"toc\" aria-label=\"Report sections\">\n")
                .append("<a href=\"#summary\">Run summary</a>\n")
                .append("<a href=\"#score\">Soft score summary</a>\n")
                .append("<a href=\"#staffing\">Staffing check</a>\n")
                .append("<a href=\"#weekly-load\">Teacher weekly load</a>\n")
                .append("<a href=\"#class-gaps\">Class gaps</a>\n")
                .append("<a href=\"#teacher-gaps\">Teacher gaps</a>\n")
                .append("<a href=\"#repeated-subjects\">Repeated subjects in a day</a>\n")
                .append("<a href=\"#late-heavy\">Late heavy lessons</a>\n")
                .append("<a href=\"#index\">Contents index</a>\n")
                .append("<a href=\"#class-grids\">Class weekly grids</a>\n")
                .append("<a href=\"#teacher-grids\">Teacher weekly grids</a>\n")
                .append("</nav>\n");
    }

    private static void appendRunSummary(
            StringBuilder sb,
            TimetableSolution solution,
            ScoreEvaluator.ScoreReport report,
            RunInfo run
    ) {
        SolverSettings settings = solution.getSolverSettings();
        String timefoldScore = solution.getScore() == null ? "not scored" : solution.getScore().toString();
        boolean match = solution.getScore() != null && solution.getScore().equals(report.totalScore());
        sb.append("<main class=\"page\">\n")
                .append("<section id=\"summary\" class=\"panel\">\n")
                .append("<h2>Run summary</h2>\n")
                .append("<table class=\"kv\"><tbody>\n");
        appendKeyValue(sb, "Scenario", solution.getScenario());
        appendKeyValue(sb, "Note", solution.getNote());
        appendKeyValue(sb, "Dataset", run.datasetLabel());
        appendKeyValue(sb, "Academic year", solution.getAcademicYear().label() + " ("
                + solution.getAcademicYear().startDate() + " to " + solution.getAcademicYear().endDate() + ")");
        appendKeyValue(sb, "Seed", Long.toString(run.seed()));
        appendKeyValue(sb, "Solve budget", run.solveBudgetSeconds() + " s");
        appendKeyValue(sb, "Measured wall time", run.wallElapsed().toMillis() + " ms");
        appendKeyValue(sb, "Generated at", run.generatedAt());
        appendKeyValue(sb, "Classes / teachers / rooms", solution.getClasses().size() + " / "
                + solution.getTeachers().size() + " / " + solution.getRooms().size());
        appendKeyValue(sb, "Enabled time slots", Integer.toString(solution.getEnabledTimeSlots().size()));
        appendKeyValue(sb, "Placed (slot + room)", report.placedLessons() + " / " + report.totalLessons()
                + " (not fully placed: " + report.unplacedLessons() + ")");
        appendKeyValue(sb, "Complete / hard-valid", (report.complete() ? "yes" : "no") + " / "
                + (report.hardValid() ? "PASS" : "FAIL"));
        appendKeyValue(sb, "Timefold score", timefoldScore);
        appendKeyValue(sb, "Independent evaluator score", report.totalScore()
                + (match ? " (MATCH)" : " (MISMATCH)"));
        appendKeyValue(sb, "Weights (classGap / teacherGap / heavySubject / subjectSpread)",
                settings.classGapWeight() + " / " + settings.teacherGapWeight() + " / "
                        + settings.heavySubjectWeight() + " / " + settings.subjectSpreadWeight());
        appendKeyValue(sb, "Weekly teaching limit (hard, global)",
                Integer.toString(settings.weeklyHoursLimit()));
        String overrides = solution.getTeachers().stream()
                .filter(teacher -> teacher.weeklyMaxHours() != null)
                .sorted(Comparator.comparing(Teacher::id))
                .map(teacher -> teacher.id() + "=" + teacher.weeklyMaxHours())
                .collect(Collectors.joining(", "));
        appendKeyValue(sb, "Teacher weekly limit overrides (approved overtime)",
                overrides.isEmpty() ? "none" : overrides);
        appendKeyValue(sb, "Effective weekly limit rule",
                "per-teacher override when set, otherwise the global hard limit; placed periods above it violate H-09");
        appendKeyValue(sb, "Heavy subject coefficient threshold (strictly greater than)",
                settings.heavySubjectCoefficientThreshold().toPlainString());
        sb.append("</tbody></table>\n");

        if (!report.validation().violations().isEmpty()) {
            sb.append("<h3>Independent hard-rule violations</h3>\n")
                    .append("<div class=\"table-scroll\"><table><thead><tr>")
                    .append("<th>Rule</th><th>Message</th><th>Penalty units</th><th>Lessons</th>")
                    .append("</tr></thead><tbody>\n");
            for (var violation : report.validation().violations()) {
                sb.append("<tr><td>").append(escape(violation.ruleId()))
                        .append("</td><td>").append(escape(violation.message()))
                        .append("</td><td class=\"num\">").append(violation.penaltyUnits())
                        .append("</td><td>").append(escape(String.join(", ", violation.lessonIds())))
                        .append("</td></tr>\n");
            }
            sb.append("</tbody></table></div>\n");
        }
        sb.append("</section>\n");
    }

    private static void appendKeyValue(StringBuilder sb, String key, String value) {
        sb.append("<tr><th scope=\"row\">")
                .append(escape(key))
                .append("</th><td>")
                .append(escape(value))
                .append("</td></tr>\n");
    }

    private static void appendScoreSummary(
            StringBuilder sb,
            ScoreEvaluator.ScoreReport report,
            int repeatedGroups,
            int lateHeavyLessons
    ) {
        ScoreEvaluator.ScoreBreakdown penalties = report.penalties();
        ScoreEvaluator.SoftMeasures measures = report.measures();
        sb.append("<section id=\"score\" class=\"panel\">\n")
                .append("<h2>Soft score summary</h2>\n")
                .append("<div class=\"table-scroll\"><table><thead><tr>")
                .append("<th>Rule</th><th>Measure</th><th>Weighted penalty</th>")
                .append("</tr></thead><tbody>\n")
                .append("<tr><td>S-01 Class gaps</td><td>")
                .append(measures.classGaps()).append(" gap periods</td><td class=\"num\">")
                .append(penalties.classGapPenalty()).append("</td></tr>\n")
                .append("<tr><td>S-02 Teacher gaps</td><td>")
                .append(measures.teacherGaps()).append(" gap periods</td><td class=\"num\">")
                .append(penalties.teacherGapPenalty()).append("</td></tr>\n")
                .append("<tr><td>S-03 Heavy subjects early</td><td>")
                .append(measures.heavyEarliness()).append(" earliness units across ")
                .append(lateHeavyLessons).append(" late heavy lessons</td><td class=\"num\">")
                .append(penalties.heavySubjectPenalty()).append("</td></tr>\n")
                .append("<tr><td>S-04 Spread subject hours</td><td>")
                .append(measures.subjectSpreadRepeats()).append(" repeated occurrences across ")
                .append(repeatedGroups).append(" class/subject/day groups</td><td class=\"num\">")
                .append(penalties.subjectSpreadPenalty()).append("</td></tr>\n")
                .append("<tr class=\"total\"><td>Total soft penalty</td><td></td><td class=\"num\">")
                .append(penalties.totalSoftPenalty()).append("</td></tr>\n")
                .append("</tbody></table></div>\n")
                .append("<p class=\"hint\">Soft score: <span class=\"mono\">")
                .append(escape(report.totalScore().toString()))
                .append("</span>. Weights are listed in the run summary. The weekly teaching limit is a hard rule ")
                .append("(H-09), not a soft penalty.</p>\n")
                .append("</section>\n");
    }

    private static void appendStaffing(
            StringBuilder sb,
            List<StaffingShortageAnalyzer.SubjectShortage> shortages
    ) {
        sb.append("<section id=\"staffing\" class=\"panel\">\n")
                .append("<h2>Staffing check (H-09 weekly limit)</h2>\n")
                .append("<p class=\"section-summary\">Each teacher's assigned weekly periods must fit within the ")
                .append("effective hard weekly limit (per-teacher approved overtime override, otherwise the global ")
                .append("limit). A subject is short when its current teacher assignments exceed that limit; the ")
                .append("shortage is the number of periods that cannot be placed without violating H-09.</p>\n");
        if (shortages.isEmpty()) {
            sb.append("<p>All subjects have enough teacher capacity within the weekly hard limit.</p>\n");
        } else {
            sb.append("<div class=\"table-scroll\"><table><thead><tr>")
                    .append("<th>Subject</th><th>Name</th><th>Required periods</th>")
                    .append("<th>Teacher capacity</th><th>Teachers over limit</th><th>Shortage periods</th>")
                    .append("</tr></thead><tbody>\n");
            for (StaffingShortageAnalyzer.SubjectShortage shortage : shortages) {
                sb.append("<tr><td>").append(escape(shortage.subjectCode()))
                        .append("</td><td>").append(escape(shortage.subjectName()))
                        .append("</td><td class=\"num\">").append(shortage.requiredPeriods())
                        .append("</td><td class=\"num\">").append(shortage.teacherCapacityPeriods())
                        .append("</td><td class=\"num\">").append(shortage.teachersOverLimit())
                        .append("</td><td class=\"num\"><span class=\"badge warn\">")
                        .append(shortage.shortagePeriods()).append("</span></td></tr>\n");
            }
            sb.append("</tbody></table></div>\n");
        }
        sb.append("</section>\n");
    }

    private static void appendWeeklyLoad(
            StringBuilder sb,
            List<ScoreEvaluator.TeacherWeeklyLoad> loads
    ) {
        sb.append("<section id=\"weekly-load\" class=\"panel\">\n")
                .append("<h2>Teacher weekly load (H-09)</h2>\n")
                .append("<p class=\"section-summary\">Placed periods across all classes compared with each ")
                .append("teacher's effective hard weekly limit. A teacher strictly above the limit violates H-09.</p>\n")
                .append("<div class=\"table-scroll\"><table><thead><tr>")
                .append("<th>Teacher</th><th>Name</th><th>Subject</th><th>Placed periods</th>")
                .append("<th>Effective weekly limit</th><th>Limit source</th><th>Status</th>")
                .append("</tr></thead><tbody>\n");
        for (ScoreEvaluator.TeacherWeeklyLoad load : loads) {
            sb.append("<tr").append(load.violation() ? "" : " class=\"zero\"").append("><td>")
                    .append(escape(load.teacherId()))
                    .append("</td><td>").append(escape(load.teacherName()))
                    .append("</td><td>").append(escape(load.subjectCode()))
                    .append("</td><td class=\"num\">").append(load.placedPeriods())
                    .append("</td><td class=\"num\">").append(load.effectiveLimit())
                    .append("</td><td>").append(load.override() ? "Teacher override" : "Global")
                    .append("</td><td>");
            if (load.violation()) {
                sb.append("<span class=\"badge warn\">H-09 VIOLATION: excess ")
                        .append(load.excess()).append("</span>");
            } else {
                sb.append("OK");
            }
            sb.append("</td></tr>\n");
        }
        sb.append("</tbody></table></div>\n</section>\n");
    }

    private static void appendUnplacedReasons(
            StringBuilder sb,
            List<UnplacedReasonAnalyzer.UnplacedLessonReason> reasons
    ) {
        if (reasons.isEmpty()) {
            return;
        }
        sb.append("<section id=\"unplaced\" class=\"panel\">\n")
                .append("<h2>Unplaced lessons</h2>\n")
                .append("<div class=\"table-scroll\"><table><thead><tr>")
                .append("<th>Lesson</th><th>Subject</th><th>Teacher</th><th>Reason</th><th>Context</th>")
                .append("</tr></thead><tbody>\n");
        for (UnplacedReasonAnalyzer.UnplacedLessonReason reason : reasons) {
            sb.append("<tr><td>").append(escape(reason.lessonId()))
                    .append("</td><td>").append(escape(reason.subjectCode()))
                    .append("</td><td>").append(escape(reason.teacherId()))
                    .append("</td><td><span class=\"badge warn\">").append(escape(reason.code().name()))
                    .append("</span></td><td class=\"context\">").append(escape(reason.context()))
                    .append("</td></tr>\n");
        }
        sb.append("</tbody></table></div>\n</section>\n");
    }

    private static void appendIndex(StringBuilder sb, TimetableSolution solution) {
        List<SchoolClass> classes = solution.getClasses().stream()
                .sorted(Comparator.comparing(SchoolClass::id))
                .toList();
        List<Teacher> teachers = solution.getTeachers().stream()
                .sorted(Comparator.comparing(Teacher::id))
                .toList();
        sb.append("<section id=\"index\" class=\"panel\">\n")
                .append("<h2>Contents index</h2>\n")
                .append("<div class=\"index-grid\">\n")
                .append("<div><h3>Classes (").append(classes.size()).append(")</h3><p class=\"links\">\n");
        for (SchoolClass schoolClass : classes) {
            sb.append("<a href=\"#class-").append(escape(schoolClass.id())).append("\">")
                    .append(escape(schoolClass.id())).append(" &mdash; ").append(escape(schoolClass.name()))
                    .append("</a>\n");
        }
        sb.append("</p></div>\n")
                .append("<div><h3>Teachers (").append(teachers.size()).append(")</h3><p class=\"links\">\n");
        for (Teacher teacher : teachers) {
            sb.append("<a href=\"#teacher-").append(escape(teacher.id())).append("\">")
                    .append(escape(teacher.id())).append(" &mdash; ").append(escape(teacher.name()))
                    .append("</a>\n");
        }
        sb.append("</p></div>\n</div>\n</section>\n");
    }

    private static void appendClassGaps(
            StringBuilder sb,
            List<ScoreEvaluator.ResourceGapDetail> details,
            ScoreEvaluator.ScoreReport report
    ) {
        sb.append("<section id=\"class-gaps\" class=\"panel\">\n")
                .append("<h2>S-01 Class gaps</h2>\n")
                .append("<p class=\"section-summary\">Total: <strong>")
                .append(report.measures().classGaps())
                .append("</strong> gap periods; weighted penalty <strong>")
                .append(report.penalties().classGapPenalty())
                .append("</strong>. A gap is an empty period strictly between the first and last placed lesson ")
                .append("of a class on a day; periods before the first and after the last placed lesson are not gaps, ")
                .append("and lunch is included when it lies between them (provisional P0-2 measure).</p>\n")
                .append("<div class=\"table-scroll\"><table><thead><tr>")
                .append("<th>Class</th><th>Name</th><th>Gap periods</th><th>Weighted penalty</th>")
                .append("<th>Gap details (day: periods)</th></tr></thead><tbody>\n");
        for (ScoreEvaluator.ResourceGapDetail detail : details) {
            sb.append("<tr").append(detail.gapCount() == 0 ? " class=\"zero\"" : "").append("><td>")
                    .append(escape(detail.resourceId()))
                    .append("</td><td>").append(escape(detail.resourceName()))
                    .append("</td><td class=\"num\">").append(detail.gapCount())
                    .append("</td><td class=\"num\">").append(detail.weightedPenalty())
                    .append("</td><td>").append(escape(formatDayGaps(detail.days())))
                    .append("</td></tr>\n");
        }
        sb.append("</tbody></table></div>\n</section>\n");
    }

    private static void appendTeacherGaps(
            StringBuilder sb,
            List<ScoreEvaluator.ResourceGapDetail> details,
            ScoreEvaluator.ScoreReport report
    ) {
        sb.append("<section id=\"teacher-gaps\" class=\"panel\">\n")
                .append("<h2>S-02 Teacher gaps</h2>\n")
                .append("<p class=\"section-summary\">Total: <strong>")
                .append(report.measures().teacherGaps())
                .append("</strong> gap periods; weighted penalty <strong>")
                .append(report.penalties().teacherGapPenalty())
                .append("</strong>. Same gap definition applied to each teacher's placed lessons across all classes.</p>\n")
                .append("<div class=\"table-scroll\"><table><thead><tr>")
                .append("<th>Teacher</th><th>Name</th><th>Gap periods</th><th>Weighted penalty</th>")
                .append("<th>Gap details (day: periods)</th></tr></thead><tbody>\n");
        for (ScoreEvaluator.ResourceGapDetail detail : details) {
            sb.append("<tr").append(detail.gapCount() == 0 ? " class=\"zero\"" : "").append("><td>")
                    .append(escape(detail.resourceId()))
                    .append("</td><td>").append(escape(detail.resourceName()))
                    .append("</td><td class=\"num\">").append(detail.gapCount())
                    .append("</td><td class=\"num\">").append(detail.weightedPenalty())
                    .append("</td><td>").append(escape(formatDayGaps(detail.days())))
                    .append("</td></tr>\n");
        }
        sb.append("</tbody></table></div>\n</section>\n");
    }

    private static String formatDayGaps(List<ScoreEvaluator.DayGap> days) {
        if (days.isEmpty()) {
            return "none";
        }
        return days.stream()
                .map(day -> day.dayName() + ": " + day.gapPeriods().stream()
                        .map(period -> "P" + period)
                        .collect(Collectors.joining(", ")))
                .collect(Collectors.joining("; "));
    }

    private static void appendRepeatedSubjects(
            StringBuilder sb,
            List<ScoreEvaluator.RepeatedSubjectOccurrence> repeated,
            ScoreEvaluator.ScoreReport report
    ) {
        sb.append("<section id=\"repeated-subjects\" class=\"panel\">\n")
                .append("<h2>S-04 Repeated subjects in a day</h2>\n")
                .append("<p class=\"section-summary\">Total: <strong>")
                .append(report.measures().subjectSpreadRepeats())
                .append("</strong> repeated occurrences across <strong>")
                .append(repeated.size())
                .append("</strong> class/subject/day groups; weighted penalty <strong>")
                .append(report.penalties().subjectSpreadPenalty())
                .append("</strong>. Repeat penalty per group = occurrences - 1.</p>\n");
        if (repeated.isEmpty()) {
            sb.append("<p>No class-subject occurrences are repeated on the same day.</p>\n</section>\n");
            return;
        }
        sb.append("<div class=\"table-scroll\"><table><thead><tr>")
                .append("<th>Class</th><th>Subject</th><th>Day</th><th>Occurrences</th>")
                .append("<th>Repeat penalty</th><th>Periods</th><th>Lessons</th>")
                .append("<th>Teachers</th><th>Rooms</th><th>Weighted penalty</th>")
                .append("</tr></thead><tbody>\n");
        for (ScoreEvaluator.RepeatedSubjectOccurrence item : repeated) {
            sb.append("<tr><td>").append(escape(item.classId()))
                    .append("</td><td title=\"").append(escape(item.subjectName())).append("\">")
                    .append(escape(item.subjectCode()))
                    .append("</td><td>").append(escape(item.dayName()))
                    .append("</td><td class=\"num\">").append(item.occurrenceCount())
                    .append("</td><td class=\"num\">").append(item.repeatCount())
                    .append("</td><td>").append(escape(item.periodNos().stream()
                            .map(period -> "P" + period).collect(Collectors.joining(", "))))
                    .append("</td><td class=\"ids\">").append(escape(String.join(", ", item.lessonIds())))
                    .append("</td><td>").append(escape(String.join(", ", item.teacherIds())))
                    .append("</td><td>").append(escape(String.join(", ", item.roomIds())))
                    .append("</td><td class=\"num\">").append(item.weightedPenalty())
                    .append("</td></tr>\n");
        }
        sb.append("</tbody></table></div>\n</section>\n");
    }

    private static void appendLateHeavy(
            StringBuilder sb,
            GridLayout layout,
            List<ScoreEvaluator.LateHeavyLesson> lateHeavy,
            ScoreEvaluator.ScoreReport report,
            SolverSettings settings
    ) {
        sb.append("<section id=\"late-heavy\" class=\"panel\">\n")
                .append("<h2>S-03 Late heavy lessons</h2>\n")
                .append("<p class=\"section-summary\">A heavy subject has coefficient strictly greater than the ")
                .append("configured threshold (")
                .append(escape(settings.heavySubjectCoefficientThreshold().toPlainString()))
                .append("). A late heavy lesson is a placed heavy lesson after P1 (periodNo &gt; 1), ")
                .append("contributing <span class=\"mono\">periodNo - 1</span> earliness units. Total: ")
                .append("<strong>").append(lateHeavy.size()).append("</strong> late heavy lessons, <strong>")
                .append(report.measures().heavyEarliness()).append("</strong> earliness units, weight ")
                .append(settings.heavySubjectWeight()).append(", weighted penalty <strong>")
                .append(report.penalties().heavySubjectPenalty()).append("</strong>.</p>\n");

        Map<String, Long> counts = lateHeavy.stream().collect(Collectors.groupingBy(
                lesson -> cellKey(lesson.dayNo(), lesson.periodNo()),
                TreeMap::new,
                Collectors.counting()
        ));
        sb.append("<h3>Late heavy lessons by day and period</h3>\n")
                .append("<div class=\"table-scroll\"><table class=\"compact\"><thead><tr><th>Day</th>");
        for (int period : layout.periods()) {
            sb.append("<th>P").append(period).append("</th>");
        }
        sb.append("<th>Total</th></tr></thead><tbody>\n");
        long grandTotal = 0;
        long[] columnTotals = new long[layout.periods().size()];
        for (int day : layout.days()) {
            sb.append("<tr><th scope=\"row\">").append(escape(layout.dayNames().getOrDefault(day, "Day" + day)))
                    .append("</th>");
            long rowTotal = 0;
            for (int index = 0; index < layout.periods().size(); index++) {
                int period = layout.periods().get(index);
                long count = counts.getOrDefault(cellKey(day, period), 0L);
                rowTotal += count;
                grandTotal += count;
                columnTotals[index] += count;
                sb.append("<td class=\"num").append(count == 0 ? " zero-cell" : "").append("\">")
                        .append(count).append("</td>");
            }
            sb.append("<td class=\"num\"><strong>").append(rowTotal).append("</strong></td></tr>\n");
        }
        sb.append("<tr class=\"total\"><th scope=\"row\">Total</th>");
        for (int index = 0; index < layout.periods().size(); index++) {
            sb.append("<td class=\"num\">").append(columnTotals[index]).append("</td>");
        }
        sb.append("<td class=\"num\"><strong>").append(grandTotal).append("</strong></td></tr>\n")
                .append("</tbody></table></div>\n");

        if (lateHeavy.isEmpty()) {
            sb.append("<p>There are no late heavy lessons in this result.</p>\n</section>\n");
            return;
        }
        sb.append("<details open>\n<summary>Late heavy lesson details (")
                .append(lateHeavy.size()).append(" rows)</summary>\n")
                .append("<div class=\"table-scroll\"><table><thead><tr>")
                .append("<th>Day</th><th>Period</th><th>Class</th><th>Subject</th><th>Coefficient</th>")
                .append("<th>Teacher</th><th>Room</th><th>Lesson</th><th>Earliness units</th><th>Weighted penalty</th>")
                .append("</tr></thead><tbody>\n");
        for (ScoreEvaluator.LateHeavyLesson lesson : lateHeavy) {
            sb.append("<tr><td>").append(escape(lesson.dayName()))
                    .append("</td><td class=\"num\">P").append(lesson.periodNo())
                    .append("</td><td>").append(escape(lesson.classId()))
                    .append("</td><td title=\"").append(escape(lesson.subjectName())).append("\">")
                    .append(escape(lesson.subjectCode()))
                    .append("</td><td class=\"num\">").append(lesson.coefficient().toPlainString())
                    .append("</td><td title=\"").append(escape(lesson.teacherName())).append("\">")
                    .append(escape(lesson.teacherId()))
                    .append("</td><td>").append(escape(lesson.roomId()))
                    .append("</td><td>").append(escape(lesson.lessonId()))
                    .append("</td><td class=\"num\">").append(lesson.earlinessPenaltyUnits())
                    .append("</td><td class=\"num\">").append(lesson.weightedPenalty())
                    .append("</td></tr>\n");
        }
        sb.append("</tbody></table></div>\n</details>\n</section>\n");
    }

    private static void appendGrids(
            StringBuilder sb,
            TimetableSolution solution,
            ScoreEvaluator.ScoreReport report,
            GridLayout layout,
            Map<String, Set<String>> classGapCells,
            Map<String, Set<String>> teacherGapCells,
            Map<String, ScoreEvaluator.ResourceGapDetail> classGapById,
            Map<String, ScoreEvaluator.ResourceGapDetail> teacherGapById,
            Map<String, ScoreEvaluator.TeacherWeeklyLoad> weeklyLoadByTeacher
    ) {
        sb.append("<section id=\"class-grids\">\n")
                .append("<h2>Class weekly grids</h2>\n")
                .append("<p class=\"hint\">Rows are teaching days, columns are periods. Each cell shows subject, ")
                .append("teacher and room. Highlighted <span class=\"legend-gap\">gap</span> cells are empty periods ")
                .append("strictly between the first and last lesson of that class on that day.</p>\n");
        List<SchoolClass> classes = solution.getClasses().stream()
                .sorted(Comparator.comparing(SchoolClass::id))
                .toList();
        for (SchoolClass schoolClass : classes) {
            List<Lesson> classLessons = solution.getLessons().stream()
                    .filter(lesson -> lesson.getSchoolClass().id().equals(schoolClass.id()))
                    .toList();
            long placedCount = classLessons.stream().filter(Lesson::isPlaced).count();
            List<String> unplacedIds = classLessons.stream()
                    .filter(lesson -> !lesson.isPlaced())
                    .map(Lesson::getId)
                    .sorted()
                    .toList();
            Map<String, List<Lesson>> byCell = placedByCell(solution,
                    lesson -> lesson.getSchoolClass().id().equals(schoolClass.id()));
            ScoreEvaluator.ResourceGapDetail gapDetail = classGapById.get(schoolClass.id());
            long gapCount = gapDetail == null ? 0 : gapDetail.gapCount();
            long gapPenalty = gapDetail == null ? 0 : gapDetail.weightedPenalty();
            String homeRoom = schoolClass.homeRoom() == null ? "none"
                    : schoolClass.homeRoom().id() + " (" + schoolClass.homeRoom().name() + ")";
            sb.append("<article class=\"grid-card\" id=\"class-").append(escape(schoolClass.id())).append("\">\n")
                    .append("<h3>Class ").append(escape(schoolClass.id())).append(" &mdash; ")
                    .append(escape(schoolClass.name())).append("</h3>\n")
                    .append("<p class=\"meta\"><strong>Home room:</strong> ").append(escape(homeRoom))
                    .append(" &middot; <strong>Level / stream:</strong> ").append(escape(schoolClass.level()))
                    .append(" / ").append(escape(schoolClass.stream()))
                    .append(" &middot; <strong>Placed:</strong> ").append(placedCount).append(" / ")
                    .append(classLessons.size())
                    .append(" &middot; <strong>Class gaps:</strong> ").append(gapCount)
                    .append(" (weighted penalty ").append(gapPenalty).append(")</p>\n");
            if (!unplacedIds.isEmpty()) {
                sb.append("<p class=\"unplaced\"><strong>Unplaced:</strong> ")
                        .append(escape(String.join(", ", unplacedIds))).append("</p>\n");
            }
            appendGridTable(sb, layout, byCell, classGapCells.getOrDefault(schoolClass.id(), Set.of()), false);
            sb.append("</article>\n");
        }
        sb.append("</section>\n");

        sb.append("<section id=\"teacher-grids\">\n")
                .append("<h2>Teacher weekly grids</h2>\n")
                .append("<p class=\"hint\">Rows are teaching days, columns are periods. Each cell shows subject, ")
                .append("class and room. Highlighted <span class=\"legend-gap\">gap</span> cells are empty periods ")
                .append("strictly between the first and last lesson of that teacher on that day.</p>\n");
        List<Teacher> teachers = solution.getTeachers().stream()
                .sorted(Comparator.comparing(Teacher::id))
                .toList();
        for (Teacher teacher : teachers) {
            List<Lesson> teacherLessons = solution.getLessons().stream()
                    .filter(lesson -> lesson.getTeacher().id().equals(teacher.id()))
                    .toList();
            long placedCount = teacherLessons.stream().filter(Lesson::isPlaced).count();
            Map<String, List<Lesson>> byCell = placedByCell(solution,
                    lesson -> lesson.getTeacher().id().equals(teacher.id()));
            ScoreEvaluator.ResourceGapDetail gapDetail = teacherGapById.get(teacher.id());
            long gapCount = gapDetail == null ? 0 : gapDetail.gapCount();
            long gapPenalty = gapDetail == null ? 0 : gapDetail.weightedPenalty();
            ScoreEvaluator.TeacherWeeklyLoad load = weeklyLoadByTeacher.get(teacher.id());
            int weeklyLimit = load == null ? 0 : load.effectiveLimit();
            String limitSource = teacher.weeklyMaxHours() == null ? "global" : "teacher override";
            String violationBadge = load != null && load.violation()
                    ? " <span class=\"badge warn\">H-09 violation: " + load.placedPeriods()
                    + " vs " + load.effectiveLimit() + " (excess " + load.excess() + ")</span>"
                    : "";
            sb.append("<article class=\"grid-card\" id=\"teacher-").append(escape(teacher.id())).append("\">\n")
                    .append("<h3>Teacher ").append(escape(teacher.id())).append(" &mdash; ")
                    .append(escape(teacher.name())).append("</h3>\n")
                    .append("<p class=\"meta\"><strong>Subject:</strong> ").append(escape(teacher.subjectCode()))
                    .append(" &middot; <strong>Daily max:</strong> ")
                    .append(teacher.dailyMaxHours() == null ? "none" : teacher.dailyMaxHours())
                    .append(" &middot; <strong>Weekly limit:</strong> ").append(weeklyLimit)
                    .append(" (").append(limitSource).append(")")
                    .append(" &middot; <strong>Placed periods:</strong> ").append(placedCount)
                    .append(" &middot; <strong>Teacher gaps:</strong> ").append(gapCount)
                    .append(" (weighted penalty ").append(gapPenalty).append(")")
                    .append(violationBadge).append("</p>\n");
            appendGridTable(sb, layout, byCell, teacherGapCells.getOrDefault(teacher.id(), Set.of()), true);
            sb.append("</article>\n");
        }
        sb.append("</section>\n");
    }

    private static void appendGridTable(
            StringBuilder sb,
            GridLayout layout,
            Map<String, List<Lesson>> byCell,
            Set<String> gapCells,
            boolean teacherView
    ) {
        sb.append("<div class=\"table-scroll\"><table class=\"grid\"><thead><tr><th class=\"day-col\">Day</th>");
        for (int period : layout.periods()) {
            String time = layout.periodTimes().get(period);
            sb.append("<th>P").append(period);
            if (time != null && !time.isBlank()) {
                sb.append("<br><span class=\"time\">").append(escape(time)).append("</span>");
            }
            sb.append("</th>");
        }
        sb.append("</tr></thead><tbody>\n");
        for (int day : layout.days()) {
            sb.append("<tr><th scope=\"row\" class=\"day-col\">")
                    .append(escape(layout.dayNames().getOrDefault(day, "Day" + day))).append("</th>");
            for (int period : layout.periods()) {
                String key = cellKey(day, period);
                List<Lesson> cellLessons = byCell.getOrDefault(key, List.of());
                TimeSlot slot = layout.slotByKey().get(key);
                if (!cellLessons.isEmpty()) {
                    sb.append("<td class=\"lesson-cell\">");
                    for (Lesson lesson : cellLessons) {
                        String secondLine = teacherView
                                ? lesson.getSchoolClass().id() + " \u00b7 " + lesson.getRoom().id()
                                : lesson.getTeacher().id() + " \u00b7 " + lesson.getRoom().id();
                        String title = "Lesson " + lesson.getId() + ": " + lesson.getSubject().name()
                                + ", " + (teacherView
                                ? "class " + lesson.getSchoolClass().name()
                                : "teacher " + lesson.getTeacher().name())
                                + ", room " + lesson.getRoom().name() + " (" + lesson.getRoom().id() + ")";
                        sb.append("<div class=\"lesson\" title=\"").append(escape(title)).append("\">")
                                .append("<span class=\"subject\">").append(escape(lesson.getSubject().code()))
                                .append("</span><span class=\"sub\">").append(escape(secondLine))
                                .append("</span></div>");
                    }
                    sb.append("</td>");
                } else if (slot != null && !slot.enabled()) {
                    sb.append("<td class=\"disabled\">disabled</td>");
                } else if (gapCells.contains(key)) {
                    sb.append("<td class=\"gap\" title=\"Gap period\">gap</td>");
                } else {
                    sb.append("<td class=\"empty\"></td>");
                }
            }
            sb.append("</tr>\n");
        }
        sb.append("</tbody></table></div>\n");
    }

    private static Map<String, Set<String>> gapCells(List<ScoreEvaluator.ResourceGapDetail> details) {
        Map<String, Set<String>> result = new HashMap<>();
        for (ScoreEvaluator.ResourceGapDetail detail : details) {
            Set<String> cells = new TreeSet<>();
            for (ScoreEvaluator.DayGap day : detail.days()) {
                for (int period : day.gapPeriods()) {
                    cells.add(cellKey(day.dayNo(), period));
                }
            }
            result.put(detail.resourceId(), cells);
        }
        return result;
    }

    private static Map<String, List<Lesson>> placedByCell(
            TimetableSolution solution,
            Predicate<Lesson> filter
    ) {
        Map<String, List<Lesson>> byCell = new LinkedHashMap<>();
        for (Lesson lesson : solution.getLessons()) {
            if (!lesson.isPlaced() || !filter.test(lesson)) {
                continue;
            }
            String key = cellKey(lesson.getTimeSlot().dayNo(), lesson.getTimeSlot().periodNo());
            byCell.computeIfAbsent(key, ignored -> new ArrayList<>()).add(lesson);
        }
        for (List<Lesson> lessons : byCell.values()) {
            lessons.sort(Comparator.comparing(Lesson::getId));
        }
        return byCell;
    }

    private static String cellKey(int dayNo, int periodNo) {
        return dayNo + ":" + periodNo;
    }

    static String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private record GridLayout(
            List<Integer> days,
            Map<Integer, String> dayNames,
            List<Integer> periods,
            Map<Integer, String> periodTimes,
            Map<String, TimeSlot> slotByKey
    ) {
        static GridLayout from(TimetableSolution solution) {
            List<TimeSlot> slots = solution.getTimeSlots();
            TreeSet<Integer> daySet = new TreeSet<>();
            TreeSet<Integer> periodSet = new TreeSet<>();
            Map<Integer, String> dayNames = new TreeMap<>();
            for (TimeSlot slot : slots) {
                daySet.add(slot.dayNo());
                periodSet.add(slot.periodNo());
                dayNames.putIfAbsent(slot.dayNo(), slot.dayName());
            }
            Map<Integer, String> periodTimes = new TreeMap<>();
            for (int period : periodSet) {
                TimeSlot representative = slots.stream()
                        .filter(slot -> slot.periodNo() == period)
                        .sorted(Comparator.comparing(TimeSlot::enabled).reversed())
                        .findFirst()
                        .orElse(null);
                if (representative != null) {
                    periodTimes.put(period, representative.startTime() + "-" + representative.endTime());
                }
            }
            Map<String, TimeSlot> slotByKey = new HashMap<>();
            for (TimeSlot slot : slots) {
                String key = cellKey(slot.dayNo(), slot.periodNo());
                if (!slotByKey.containsKey(key) || slot.enabled()) {
                    slotByKey.put(key, slot);
                }
            }
            return new GridLayout(
                    List.copyOf(daySet),
                    Collections.unmodifiableMap(dayNames),
                    List.copyOf(periodSet),
                    Collections.unmodifiableMap(periodTimes),
                    Collections.unmodifiableMap(slotByKey)
            );
        }
    }

    private static final String CSS = """
            :root {
              --bg: #f4f6f9;
              --panel: #ffffff;
              --ink: #1f2933;
              --muted: #64707d;
              --line: #d7dde5;
              --accent: #1d4ed8;
              --gap-bg: #fff3cd;
              --gap-ink: #7a5200;
              --disabled-bg: #eceff3;
              --warn-bg: #fff1f0;
              --warn-ink: #a8071a;
              --ok-bg: #e8f5ec;
              --ok-ink: #116329;
            }
            * { box-sizing: border-box; }
            html { scroll-behavior: smooth; }
            body {
              margin: 0;
              font-family: "Segoe UI", Roboto, Helvetica, Arial, sans-serif;
              font-size: 14px;
              line-height: 1.45;
              color: var(--ink);
              background: var(--bg);
            }
            .mono { font-family: Consolas, "Courier New", monospace; }
            header.hero {
              padding: 26px 32px 22px;
              color: #fff;
              background: linear-gradient(135deg, #12356d 0%, #1d4ed8 100%);
            }
            header.hero h1 { margin: 4px 0 4px; font-size: 28px; font-weight: 650; }
            .eyebrow { margin: 0; text-transform: uppercase; letter-spacing: .08em; font-size: 11px; opacity: .85; }
            .subtitle { margin: 0 0 16px; opacity: .92; }
            .cards { display: flex; flex-wrap: wrap; gap: 10px; }
            .card {
              min-width: 170px;
              padding: 9px 12px;
              border: 1px solid rgba(255,255,255,.22);
              border-radius: 8px;
              background: rgba(255,255,255,.11);
              display: flex;
              flex-direction: column;
              gap: 2px;
            }
            .card-label { font-size: 11px; text-transform: uppercase; letter-spacing: .05em; opacity: .82; }
            .card-value { font-size: 15px; font-weight: 600; }
            .card-value.ok { color: #b9f6ca; }
            .card-value.bad { color: #ffd6d6; }
            .disclaimer { margin: 14px 0 0; font-size: 12px; opacity: .9; }
            nav.toc {
              position: sticky;
              top: 0;
              z-index: 10;
              display: flex;
              flex-wrap: wrap;
              gap: 4px 16px;
              padding: 10px 32px;
              background: #ffffff;
              border-bottom: 1px solid var(--line);
              box-shadow: 0 1px 4px rgba(15, 23, 42, .06);
            }
            nav.toc a { color: var(--accent); text-decoration: none; font-weight: 600; font-size: 13px; }
            nav.toc a:hover { text-decoration: underline; }
            main.page { max-width: 1500px; margin: 0 auto; padding: 18px 24px 48px; }
            section, article.grid-card {
              background: var(--panel);
              border: 1px solid var(--line);
              border-radius: 10px;
              padding: 16px 18px;
              margin: 0 0 18px;
              box-shadow: 0 1px 2px rgba(15, 23, 42, .04);
            }
            h2 { margin: 0 0 10px; font-size: 19px; }
            h3 { margin: 0 0 8px; font-size: 16px; }
            .section-summary { margin: 0 0 12px; }
            .hint { color: var(--muted); font-size: 12.5px; margin: 0 0 12px; }
            .table-scroll { overflow-x: auto; }
            table { border-collapse: collapse; width: 100%; }
            th, td { padding: 6px 8px; border: 1px solid var(--line); text-align: left; vertical-align: top; }
            thead th { background: #f0f3f7; font-weight: 600; white-space: nowrap; }
            tbody th { background: #fafbfc; font-weight: 600; }
            td.num, th.num { text-align: right; font-variant-numeric: tabular-nums; white-space: nowrap; }
            table.kv th { width: 310px; white-space: normal; }
            table.kv td { overflow-wrap: anywhere; }
            tr.zero td { color: var(--muted); }
            tr.total td, tr.total th { background: #f0f3f7; font-weight: 700; }
            td.zero-cell { color: #9aa4af; }
            td.context { font-family: Consolas, "Courier New", monospace; font-size: 12px; overflow-wrap: anywhere; }
            td.ids { font-size: 12px; }
            .badge { display: inline-block; padding: 2px 7px; border-radius: 999px; font-size: 11.5px; font-weight: 600; }
            .badge.warn { background: var(--warn-bg); color: var(--warn-ink); border: 1px solid #ffd0cc; }
            .index-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(360px, 1fr)); gap: 16px; }
            .links { display: flex; flex-wrap: wrap; gap: 5px 8px; margin: 0; }
            .links a {
              display: inline-block;
              padding: 3px 8px;
              border: 1px solid var(--line);
              border-radius: 6px;
              background: #fafbfc;
              color: var(--accent);
              text-decoration: none;
              font-size: 12px;
            }
            .links a:hover { background: #eef4ff; }
            #class-grids, #teacher-grids { background: transparent; border: 0; box-shadow: none; padding: 0; }
            #class-grids > h2, #teacher-grids > h2 { margin-top: 8px; }
            .grid-card .meta { margin: 0 0 10px; color: var(--muted); font-size: 12.5px; }
            .grid-card .meta strong { color: var(--ink); }
            .grid-card .unplaced { margin: 0 0 10px; color: var(--warn-ink); font-size: 12.5px; }
            table.grid { width: auto; min-width: 100%; table-layout: fixed; }
            table.grid th, table.grid td { height: 58px; }
            table.grid thead th { text-align: center; font-size: 12px; }
            table.grid th.day-col { width: 92px; min-width: 92px; text-align: left; }
            table.grid .time { font-weight: 400; color: var(--muted); font-size: 10.5px; white-space: nowrap; }
            table.grid td.empty { background: #fbfcfd; }
            table.grid td.disabled { background: var(--disabled-bg); color: #9aa4af; text-align: center; font-size: 11px; }
            table.grid td.gap {
              background: var(--gap-bg);
              color: var(--gap-ink);
              text-align: center;
              font-size: 11.5px;
              font-weight: 600;
            }
            .legend-gap { background: var(--gap-bg); color: var(--gap-ink); padding: 1px 5px; border-radius: 4px; font-weight: 600; }
            table.grid td.lesson-cell { padding: 4px; }
            .lesson {
              display: flex;
              flex-direction: column;
              gap: 1px;
              padding: 3px 4px;
              border-left: 3px solid var(--accent);
              border-radius: 3px;
              background: #f5f8ff;
            }
            .lesson + .lesson { margin-top: 4px; border-left-color: var(--warn-ink); background: var(--warn-bg); }
            .lesson .subject { font-weight: 700; font-size: 12px; }
            .lesson .sub { color: var(--muted); font-size: 10.5px; white-space: nowrap; }
            details { margin-top: 12px; }
            summary { cursor: pointer; font-weight: 600; margin-bottom: 8px; }
            @media print {
              body { background: #fff; }
              nav.toc { display: none; }
              main.page { max-width: none; padding: 0; }
              section, article.grid-card { box-shadow: none; break-inside: avoid; }
              .table-scroll { overflow: visible; }
              details { display: block; }
            }
            """;
}
