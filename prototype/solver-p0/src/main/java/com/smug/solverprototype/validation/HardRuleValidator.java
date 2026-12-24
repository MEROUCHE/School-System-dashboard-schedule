package com.smug.solverprototype.validation;

import com.smug.solverprototype.domain.Lesson;
import com.smug.solverprototype.domain.Room;
import com.smug.solverprototype.domain.Teacher;
import com.smug.solverprototype.domain.TeacherUnavailability;
import com.smug.solverprototype.domain.TimetableSolution;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Independent hard-rule checker for the P0-2 prototype. It validates a solved
 * or manually changed timetable directly from the domain objects and never
 * reads the Timefold score. It intentionally duplicates the rule logic for
 * H-01..H-09 so a constraint-provider bug cannot hide itself.
 */
public final class HardRuleValidator {

    /** One hard penalty unit per violation unit, mirroring TimetableConstraintProvider. */
    static final long HARD_VIOLATION_UNITS = 1L;

    private HardRuleValidator() {
    }

    public record Violation(String ruleId, String message, long penaltyUnits, List<String> lessonIds) {
    }

    public record ValidationResult(
            List<Violation> violations,
            long hardPenaltyUnits,
            int totalLessons,
            int placedLessons,
            int unplacedLessons,
            boolean hardValid,
            boolean complete,
            List<String> unplacedLessonIds
    ) {
    }

    public static ValidationResult validate(TimetableSolution solution) {
        List<Violation> violations = new ArrayList<>();
        List<Lesson> lessons = solution.getLessons();

        List<Lesson> placed = lessons.stream()
                .filter(Lesson::isPlaced)
                .sorted(Comparator.comparing(Lesson::getId))
                .toList();
        List<String> unplacedIds = lessons.stream()
                .filter(lesson -> !lesson.isPlaced())
                .map(Lesson::getId)
                .sorted()
                .toList();

        // H-01: one placement per lesson occurrence (both variables set, or both unset).
        for (Lesson lesson : lessons.stream().sorted(Comparator.comparing(Lesson::getId)).toList()) {
            if (lesson.isPartiallyPlaced()) {
                violations.add(new Violation(
                        "H-01",
                        "Lesson " + lesson.getId() + " has only one of timeSlot/room assigned",
                        1,
                        List.of(lesson.getId())
                ));
            }
        }

        addPairClashViolations(violations, placed, "H-02", "Class",
                lesson -> lesson.getSchoolClass().id(), lesson -> lesson.getTimeSlot().id());
        addPairClashViolations(violations, placed, "H-03", "Teacher",
                lesson -> lesson.getTeacher().id(), lesson -> lesson.getTimeSlot().id());
        addPairClashViolations(violations, placed, "H-04", "Room",
                lesson -> lesson.getRoom().id(), lesson -> lesson.getTimeSlot().id());

        // H-05: enabled slots only (check any assigned slot, including a partial assignment).
        for (Lesson lesson : lessons.stream().sorted(Comparator.comparing(Lesson::getId)).toList()) {
            if (lesson.getTimeSlot() != null && !lesson.getTimeSlot().enabled()) {
                violations.add(new Violation(
                        "H-05",
                        "Lesson " + lesson.getId() + " uses disabled time slot " + lesson.getTimeSlot().id(),
                        HARD_VIOLATION_UNITS,
                        List.of(lesson.getId())
                ));
            }
        }

        // H-06: teacher unavailability.
        Set<String> unavailable = new HashSet<>();
        for (TeacherUnavailability row : solution.getTeacherUnavailabilities()) {
            unavailable.add(key(row.teacher().id(), row.timeSlot().id()));
        }
        for (Lesson lesson : lessons.stream().sorted(Comparator.comparing(Lesson::getId)).toList()) {
            if (lesson.getTimeSlot() != null
                    && unavailable.contains(key(lesson.getTeacher().id(), lesson.getTimeSlot().id()))) {
                violations.add(new Violation(
                        "H-06",
                        "Teacher " + lesson.getTeacher().id() + " is unavailable at "
                                + lesson.getTimeSlot().id() + " for lesson " + lesson.getId(),
                        HARD_VIOLATION_UNITS,
                        List.of(lesson.getId())
                ));
            }
        }

        // H-07: required room type, otherwise the class's home room.
        for (Lesson lesson : placed) {
            Room room = lesson.getRoom();
            boolean valid;
            if (lesson.getRequiredRoomType() != null) {
                valid = room.roomType().equals(lesson.getRequiredRoomType());
            } else {
                valid = room.id().equals(lesson.getHomeRoom().id());
            }
            if (!valid) {
                String expected = lesson.getRequiredRoomType() != null
                        ? "room type " + lesson.getRequiredRoomType()
                        : "home room " + lesson.getHomeRoom().id();
                violations.add(new Violation(
                        "H-07",
                        "Lesson " + lesson.getId() + " is in room " + room.id()
                                + " but requires " + expected,
                        HARD_VIOLATION_UNITS,
                        List.of(lesson.getId())
                ));
            }
        }

        // H-08: teacher daily limit (blank/null means no daily limit).
        Map<String, List<Lesson>> byTeacherDay = new TreeMap<>();
        Map<String, Teacher> teachersById = new HashMap<>();
        for (Lesson lesson : placed) {
            teachersById.put(lesson.getTeacher().id(), lesson.getTeacher());
            String groupKey = key(lesson.getTeacher().id(), String.valueOf(lesson.getTimeSlot().dayNo()));
            byTeacherDay.computeIfAbsent(groupKey, ignored -> new ArrayList<>()).add(lesson);
        }
        for (Map.Entry<String, List<Lesson>> entry : byTeacherDay.entrySet()) {
            List<Lesson> entries = entry.getValue();
            Teacher teacher = entries.get(0).getTeacher();
            if (teacher.dailyMaxHours() == null) {
                continue;
            }
            int count = entries.size();
            if (count > teacher.dailyMaxHours()) {
                int dayNo = entries.get(0).getTimeSlot().dayNo();
                List<String> ids = entries.stream().map(Lesson::getId).sorted().toList();
                violations.add(new Violation(
                        "H-08",
                        "Teacher " + teacher.id() + " has " + count + " placed periods on day " + dayNo
                                + " (daily limit " + teacher.dailyMaxHours() + ")",
                        (count - teacher.dailyMaxHours()) * HARD_VIOLATION_UNITS,
                        ids
                ));
            }
        }

        // H-09: hard teacher weekly limit (per-teacher override or global limit).
        Map<String, List<Lesson>> byTeacherWeek = new TreeMap<>();
        for (Lesson lesson : placed) {
            teachersById.put(lesson.getTeacher().id(), lesson.getTeacher());
            byTeacherWeek.computeIfAbsent(lesson.getTeacher().id(), ignored -> new ArrayList<>()).add(lesson);
        }
        for (Map.Entry<String, List<Lesson>> entry : byTeacherWeek.entrySet()) {
            List<Lesson> entries = entry.getValue();
            Teacher teacher = teachersById.get(entry.getKey());
            int count = entries.size();
            int limit = solution.getSolverSettings().effectiveWeeklyLimit(teacher);
            if (count > limit) {
                List<String> ids = entries.stream().map(Lesson::getId).sorted().toList();
                violations.add(new Violation(
                        "H-09",
                        "Teacher " + teacher.id() + " has " + count + " placed periods"
                                + " (weekly limit " + limit + ")",
                        (count - limit) * HARD_VIOLATION_UNITS,
                        ids
                ));
            }
        }

        violations.sort(Comparator.comparing(Violation::ruleId).thenComparing(Violation::message));
        long penaltyUnits = violations.stream().mapToLong(Violation::penaltyUnits).sum();
        int placedCount = placed.size();
        int total = lessons.size();
        int unplacedCount = total - placedCount;
        boolean complete = unplacedIds.isEmpty();
        return new ValidationResult(
                List.copyOf(violations),
                penaltyUnits,
                total,
                placedCount,
                unplacedCount,
                penaltyUnits == 0,
                complete,
                unplacedIds
        );
    }

    private static void addPairClashViolations(
            List<Violation> violations,
            List<Lesson> placed,
            String ruleId,
            String resourceLabel,
            java.util.function.Function<Lesson, String> resourceId,
            java.util.function.Function<Lesson, String> slotId
    ) {
        Map<String, List<Lesson>> groups = new LinkedHashMap<>();
        for (Lesson lesson : placed) {
            groups.computeIfAbsent(key(resourceId.apply(lesson), slotId.apply(lesson)), ignored -> new ArrayList<>())
                    .add(lesson);
        }
        for (List<Lesson> group : groups.values()) {
            if (group.size() <= 1) {
                continue;
            }
            group.sort(Comparator.comparing(Lesson::getId));
            Lesson first = group.get(0);
            List<String> ids = group.stream().map(Lesson::getId).toList();
            violations.add(new Violation(
                    ruleId,
                    resourceLabel + " " + resourceId.apply(first) + " has " + group.size()
                            + " lessons in time slot " + slotId.apply(first) + ": "
                            + String.join(", ", ids),
                    (group.size() - 1L) * HARD_VIOLATION_UNITS,
                    ids
            ));
        }
    }

    private static String key(String left, String right) {
        return left + "\u0000" + right;
    }
}
