package com.smug.solverprototype.output;

import com.smug.solverprototype.domain.Lesson;
import com.smug.solverprototype.domain.SchoolClass;
import com.smug.solverprototype.domain.Teacher;
import com.smug.solverprototype.domain.TimeSlot;
import com.smug.solverprototype.domain.TimetableSolution;
import com.smug.solverprototype.scoring.ScoreEvaluator;
import com.smug.solverprototype.validation.StaffingShortageAnalyzer;
import com.smug.solverprototype.validation.UnplacedReasonAnalyzer;

import java.io.PrintStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Console output for the P0-2 prototype.
 */
public final class GridPrinter {

    private static final int DAYS = 5;
    private static final int PERIODS = 7;

    private GridPrinter() {
    }

    public static void printDatasetSummary(TimetableSolution solution, PrintStream out) {
        long enabledSlots = solution.getTimeSlots().stream().filter(TimeSlot::enabled).count();
        List<String> disabled = solution.getTimeSlots().stream()
                .filter(s -> !s.enabled())
                .map(s -> s.id() + " (" + s.label() + ")")
                .toList();
        out.println("Scenario: " + solution.getScenario());
        out.println("Academic year: " + solution.getAcademicYear().label()
                + " (" + solution.getAcademicYear().startDate() + " to " + solution.getAcademicYear().endDate() + ")");
        out.println("Classes: " + solution.getClasses().size()
                + " " + solution.getClasses().stream().map(c -> c.id() + "=" + c.name()).toList());
        out.println("Subjects: " + solution.getSubjects().size()
                + " " + solution.getSubjects().stream().map(s -> s.code() + "=" + s.name()).toList());
        out.println("Teachers: " + solution.getTeachers().size()
                + " " + solution.getTeachers().stream()
                .map(t -> t.id() + "=" + t.name() + " (" + t.subjectCode()
                        + ", dailyMax=" + (t.dailyMaxHours() == null ? "none" : t.dailyMaxHours())
                        + ", weeklyLimit=" + solution.getSolverSettings().effectiveWeeklyLimit(t)
                        + (t.weeklyMaxHours() == null ? "" : " override") + ")")
                .toList());
        out.println("Rooms: " + solution.getRooms().size()
                + " " + solution.getRooms().stream()
                .map(r -> r.id() + "=" + r.name() + " [" + r.roomType() + "]")
                .toList());
        out.println("Time slots: " + solution.getTimeSlots().size() + " total, " + enabledSlots + " enabled, "
                + disabled.size() + " disabled" + (disabled.isEmpty() ? "" : " " + disabled));
        out.println("Teacher unavailabilities: " + solution.getTeacherUnavailabilities().size()
                + " " + solution.getTeacherUnavailabilities().stream()
                .map(u -> u.teacher().id() + "@" + u.timeSlot().id())
                .toList());
        out.println("Teaching assignments: " + solution.getTeachingAssignments().size());
        Map<String, Long> lessonsPerClass = solution.getLessons().stream()
                .collect(Collectors.groupingBy(l -> l.getSchoolClass().id(), TreeMap::new, Collectors.counting()));
        out.println("Lesson occurrences: " + solution.getLessons().size() + " " + lessonsPerClass);
        out.println("Shared teachers across classes: " + sharedTeachers(solution));
        out.println("Required room types per class: " + requiredRoomTypesPerClass(solution));
        out.println("Solver settings (fictional placeholders): weights classGap="
                + solution.getSolverSettings().classGapWeight()
                + ", teacherGap=" + solution.getSolverSettings().teacherGapWeight()
                + ", heavySubject=" + solution.getSolverSettings().heavySubjectWeight()
                + ", subjectSpread=" + solution.getSolverSettings().subjectSpreadWeight()
                + "; weeklyHoursLimit=" + solution.getSolverSettings().weeklyHoursLimit() + " (hard, per-teacher overrides may apply)"
                + "; heavyThreshold=" + solution.getSolverSettings().heavySubjectCoefficientThreshold()
                + "; solveTimeLimitSeconds=" + solution.getSolverSettings().solveTimeLimitSeconds());
        List<StaffingShortageAnalyzer.SubjectShortage> shortages =
                StaffingShortageAnalyzer.analyze(solution);
        if (shortages.isEmpty()) {
            out.println("Staffing check (weekly hard limit): sufficient for every subject");
        } else {
            out.println("Staffing check (weekly hard limit): SHORT "
                    + shortages.stream()
                    .map(s -> s.subjectCode() + " short by " + s.shortagePeriods() + " period(s)"
                            + " (required " + s.requiredPeriods()
                            + ", teacher capacity " + s.teacherCapacityPeriods()
                            + ", teachers over limit " + s.teachersOverLimit() + ")")
                    .collect(Collectors.joining("; ")));
        }
    }

    public static void printResultSummary(
            TimetableSolution solution,
            Duration elapsed,
            ScoreEvaluator.ScoreReport report,
            List<UnplacedReasonAnalyzer.UnplacedLessonReason> unplacedReasons,
            PrintStream out
    ) {
        out.println();
        out.println("=== P0-2 rules solve result (experimental; independent validation) ===");
        out.println("Timefold score: " + solution.getScore());
        out.println("Independent evaluator score: " + report.totalScore()
                + (solution.getScore() != null && report.totalScore().equals(solution.getScore())
                ? " (MATCH)" : " (MISMATCH)"));
        out.println("Measured wall time: " + elapsed.toMillis() + " ms");
        out.println("Placed (slot + room): " + report.placedLessons() + " / " + report.totalLessons()
                + "; not fully placed: " + report.unplacedLessons());
        out.println("Independent hard rules H-01..H-09: " + (report.hardValid() ? "PASS" : "FAIL")
                + "; complete: " + (report.complete() ? "yes" : "no"));
        if (!report.validation().violations().isEmpty()) {
            for (var violation : report.validation().violations()) {
                out.println("  VIOLATION " + violation.ruleId() + ": " + violation.message());
            }
        }
        out.println("Soft measures: classGaps=" + report.measures().classGaps()
                + ", teacherGaps=" + report.measures().teacherGaps()
                + ", heavyEarliness=" + report.measures().heavyEarliness()
                + ", subjectSpreadRepeats=" + report.measures().subjectSpreadRepeats());
        out.println("Weighted soft penalties: classGaps=" + report.penalties().classGapPenalty()
                + ", teacherGaps=" + report.penalties().teacherGapPenalty()
                + ", heavySubject=" + report.penalties().heavySubjectPenalty()
                + ", subjectSpread=" + report.penalties().subjectSpreadPenalty()
                + ", total=" + report.penalties().totalSoftPenalty());
        if (unplacedReasons.isEmpty()) {
            out.println("Unplaced reasons: none");
        } else {
            for (UnplacedReasonAnalyzer.UnplacedLessonReason reason : unplacedReasons) {
                out.println("  UNPLACED " + reason.lessonId() + " [" + reason.code() + "] " + reason.context());
            }
        }
    }

    public static void printTimetableGrids(TimetableSolution solution, PrintStream out) {
        out.println();
        out.println("Room legend: " + solution.getRooms().stream()
                .map(r -> r.id() + "=" + r.name())
                .collect(Collectors.joining(", ")));
        List<SchoolClass> classes = solution.getClasses().stream()
                .sorted(Comparator.comparing(SchoolClass::id))
                .toList();
        for (SchoolClass schoolClass : classes) {
            printClassGrid(solution, schoolClass, out);
        }
    }

    public static void printClassGrid(TimetableSolution solution, SchoolClass schoolClass, PrintStream out) {
        List<Lesson> classLessons = solution.getLessons().stream()
                .filter(l -> l.getSchoolClass().id().equals(schoolClass.id()))
                .sorted(Comparator.comparing((Lesson l) -> l.getSubject().code())
                        .thenComparingInt(Lesson::getOccurrenceIndex))
                .toList();

        String[][] cells = new String[DAYS][PERIODS];
        for (int d = 0; d < DAYS; d++) {
            for (int p = 0; p < PERIODS; p++) {
                cells[d][p] = "";
            }
        }
        for (Lesson lesson : classLessons) {
            TimeSlot slot = lesson.getTimeSlot();
            if (!lesson.isPlaced() || slot.dayNo() < 1 || slot.dayNo() > DAYS
                    || slot.periodNo() < 1 || slot.periodNo() > PERIODS) {
                continue;
            }
            String label = lesson.getSubject().code() + "@" + lesson.getRoom().id();
            int d = slot.dayNo() - 1;
            int p = slot.periodNo() - 1;
            cells[d][p] = cells[d][p].isEmpty() ? label : cells[d][p] + "+" + label;
        }

        int dayWidth = "Day".length();
        for (int d = 0; d < DAYS; d++) {
            dayWidth = Math.max(dayWidth, dayName(d + 1).length());
        }
        int[] widths = new int[PERIODS];
        for (int p = 0; p < PERIODS; p++) {
            widths[p] = ("P" + (p + 1)).length();
            for (int d = 0; d < DAYS; d++) {
                widths[p] = Math.max(widths[p], cells[d][p].length());
            }
        }

        out.println();
        out.println("Class " + schoolClass.id() + " - " + schoolClass.name()
                + " | home room " + schoolClass.homeRoom().id() + " (" + schoolClass.homeRoom().name() + ")"
                + " | capacity " + (schoolClass.capacity() == null ? "Unlimited" : schoolClass.capacity()));
        out.println(headerRow(dayWidth, widths));
        out.println(separatorRow(dayWidth, widths));
        for (int d = 0; d < DAYS; d++) {
            StringBuilder row = new StringBuilder();
            row.append(pad(dayName(d + 1), dayWidth)).append(" |");
            for (int p = 0; p < PERIODS; p++) {
                row.append(" ").append(pad(cells[d][p].isEmpty() ? "-" : cells[d][p], widths[p])).append(" |");
            }
            out.println(row);
        }

        List<Lesson> notPlaced = classLessons.stream().filter(l -> !l.isPlaced()).toList();
        if (notPlaced.isEmpty()) {
            out.println("Unplaced: none");
        } else {
            Map<String, UnplacedReasonAnalyzer.UnplacedLessonReason> reasonsById = new LinkedHashMap<>();
            for (UnplacedReasonAnalyzer.UnplacedLessonReason reason : UnplacedReasonAnalyzer.analyze(solution)) {
                reasonsById.put(reason.lessonId(), reason);
            }
            List<String> labels = new ArrayList<>();
            for (Lesson lesson : notPlaced) {
                String slot = lesson.getTimeSlot() == null ? "null" : lesson.getTimeSlot().id();
                String room = lesson.getRoom() == null ? "null" : lesson.getRoom().id();
                UnplacedReasonAnalyzer.UnplacedLessonReason reason = reasonsById.get(lesson.getId());
                String reasonText = reason == null ? "UNKNOWN" : reason.code().name();
                labels.add(lesson.getId() + " [slot=" + slot + ", room=" + room + ", " + reasonText + "]");
            }
            out.println("Unplaced: " + String.join(", ", labels));
        }
    }

    public static String gridForClass(TimetableSolution solution, SchoolClass schoolClass) {
        java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
        try (PrintStream out = new PrintStream(buffer, true, java.nio.charset.StandardCharsets.UTF_8)) {
            printClassGrid(solution, schoolClass, out);
        }
        return buffer.toString(java.nio.charset.StandardCharsets.UTF_8);
    }

    private static String headerRow(int dayWidth, int[] widths) {
        StringBuilder row = new StringBuilder();
        row.append(pad("Day", dayWidth)).append(" |");
        for (int p = 0; p < PERIODS; p++) {
            row.append(" ").append(pad("P" + (p + 1), widths[p])).append(" |");
        }
        return row.toString();
    }

    private static String separatorRow(int dayWidth, int[] widths) {
        StringBuilder row = new StringBuilder();
        row.append("-".repeat(dayWidth)).append("-+");
        for (int p = 0; p < PERIODS; p++) {
            row.append("-".repeat(widths[p] + 2)).append("+");
        }
        return row.toString();
    }

    private static String pad(String value, int width) {
        return String.format("%-" + width + "s", value);
    }

    private static String dayName(int dayNo) {
        return switch (dayNo) {
            case 1 -> "Sunday";
            case 2 -> "Monday";
            case 3 -> "Tuesday";
            case 4 -> "Wednesday";
            case 5 -> "Thursday";
            default -> "Day" + dayNo;
        };
    }

    private static String sharedTeachers(TimetableSolution solution) {
        Map<String, List<Teacher>> byTeacher = solution.getTeachers().stream()
                .collect(Collectors.toMap(Teacher::id, t -> new ArrayList<>(List.of(t))));
        Map<String, java.util.Set<String>> classesByTeacher = new TreeMap<>();
        // Note: only teachers that teach at least one lesson are listed below.
        for (Lesson lesson : solution.getLessons()) {
            classesByTeacher.computeIfAbsent(lesson.getTeacher().id(), k -> new java.util.HashSet<>())
                    .add(lesson.getSchoolClass().id());
        }
        return classesByTeacher.entrySet().stream()
                .filter(e -> e.getValue().size() > 1)
                .map(e -> e.getKey() + " -> " + e.getValue().stream().sorted().collect(Collectors.joining(", ")))
                .collect(Collectors.joining("; "));
    }

    private static String requiredRoomTypesPerClass(TimetableSolution solution) {
        Map<String, java.util.Set<String>> typesByClass = new TreeMap<>();
        for (Lesson lesson : solution.getLessons()) {
            if (lesson.getRequiredRoomType() != null) {
                typesByClass.computeIfAbsent(lesson.getSchoolClass().id(), k -> new java.util.TreeSet<>())
                        .add(lesson.getRequiredRoomType());
            }
        }
        return typesByClass.entrySet().stream()
                .map(e -> e.getKey() + "=" + e.getValue())
                .collect(Collectors.joining("; "));
    }
}
