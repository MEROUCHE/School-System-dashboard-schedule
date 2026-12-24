package com.smug.solverprototype.output;

import com.smug.solverprototype.domain.Lesson;
import com.smug.solverprototype.domain.Room;
import com.smug.solverprototype.domain.SchoolClass;
import com.smug.solverprototype.domain.Teacher;
import com.smug.solverprototype.domain.TimeSlot;
import com.smug.solverprototype.domain.TimetableSolution;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Console output for the P0-1 prototype. Grids show whatever placement the
 * unconstrained smoke solve produced; they are not a rule-valid timetable.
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
                        + ", dailyMax=" + (t.dailyMaxHours() == null ? "none" : t.dailyMaxHours()) + ")")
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
                + "; weeklyWarningLimit=" + solution.getSolverSettings().weeklyHoursWarningLimit()
                + "; heavyThreshold=" + solution.getSolverSettings().heavySubjectCoefficientThreshold()
                + "; solveTimeLimitSeconds=" + solution.getSolverSettings().solveTimeLimitSeconds());
    }

    public static void printResultSummary(TimetableSolution solution, java.time.Duration elapsed, PrintStream out) {
        long placed = solution.getLessons().stream().filter(Lesson::isPlaced).count();
        long unplaced = solution.getLessons().size() - placed;
        out.println();
        out.println("=== P0-1 smoke solve result (placeholder only; no Section 7.3 rules yet) ===");
        out.println("Score: " + solution.getScore());
        out.println("Measured wall time: " + elapsed.toMillis() + " ms");
        out.println("Placed (slot + room): " + placed + " / " + solution.getLessons().size()
                + "; not fully placed: " + unplaced);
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
            List<String> labels = new ArrayList<>();
            for (Lesson lesson : notPlaced) {
                String slot = lesson.getTimeSlot() == null ? "null" : lesson.getTimeSlot().id();
                String room = lesson.getRoom() == null ? "null" : lesson.getRoom().id();
                labels.add(lesson.getId() + " [slot=" + slot + ", room=" + room + "]");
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
