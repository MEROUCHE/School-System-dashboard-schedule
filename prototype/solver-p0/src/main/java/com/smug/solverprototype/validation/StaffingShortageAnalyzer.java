package com.smug.solverprototype.validation;

import com.smug.solverprototype.domain.Lesson;
import com.smug.solverprototype.domain.SolverSettings;
import com.smug.solverprototype.domain.Subject;
import com.smug.solverprototype.domain.Teacher;
import com.smug.solverprototype.domain.TimetableSolution;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Checks whether the teachers of each subject can carry their assigned weekly
 * periods within the effective hard weekly limit (per-teacher override or the
 * global default). It is a planning diagnostic complementary to hard rule
 * H-09: when a subject is short, the solver cannot place every lesson without
 * violating the weekly limit, so the subject and missing period count are
 * reported before/with solving.
 *
 * <p>Shortage is measured on the current teaching assignments: for each
 * teacher, {@code max(0, assignedPeriods - effectiveWeeklyLimit)}; those excess
 * periods are summed per subject. This is deliberately based on whole-class
 * assignments (a teacher assigned 3 classes of a 6-hour subject carries 18
 * periods even if another teacher of the same subject has spare capacity).
 */
public final class StaffingShortageAnalyzer {

    private StaffingShortageAnalyzer() {
    }

    public record SubjectShortage(
            String subjectCode,
            String subjectName,
            long requiredPeriods,
            long teacherCapacityPeriods,
            long shortagePeriods,
            int teachersOverLimit
    ) {
    }

    public static List<SubjectShortage> analyze(TimetableSolution solution) {
        SolverSettings settings = solution.getSolverSettings();

        Map<String, Long> requiredBySubject = new HashMap<>();
        Map<String, String> subjectNames = new HashMap<>();
        Map<String, Long> assignedByTeacher = new HashMap<>();
        for (Lesson lesson : solution.getLessons()) {
            String subjectCode = lesson.getSubject().code();
            requiredBySubject.merge(subjectCode, 1L, Long::sum);
            subjectNames.putIfAbsent(subjectCode, lesson.getSubject().name());
            assignedByTeacher.merge(lesson.getTeacher().id(), 1L, Long::sum);
        }
        for (Subject subject : solution.getSubjects()) {
            subjectNames.putIfAbsent(subject.code(), subject.name());
        }

        Map<String, Long> capacityBySubject = new TreeMap<>();
        Map<String, Teacher> teachersById = new HashMap<>();
        for (Teacher teacher : solution.getTeachers()) {
            teachersById.put(teacher.id(), teacher);
            capacityBySubject.merge(teacher.subjectCode(),
                    (long) settings.effectiveWeeklyLimit(teacher), Long::sum);
        }

        Map<String, Long> excessBySubject = new TreeMap<>();
        Map<String, Integer> teachersOverBySubject = new TreeMap<>();
        for (Map.Entry<String, Long> entry : assignedByTeacher.entrySet()) {
            Teacher teacher = teachersById.get(entry.getKey());
            if (teacher == null) {
                continue;
            }
            int limit = settings.effectiveWeeklyLimit(teacher);
            long excess = Math.max(0L, entry.getValue() - limit);
            if (excess > 0) {
                excessBySubject.merge(teacher.subjectCode(), excess, Long::sum);
                teachersOverBySubject.merge(teacher.subjectCode(), 1, Integer::sum);
            }
        }

        List<SubjectShortage> shortages = new ArrayList<>();
        for (String subjectCode : subjectNames.keySet()) {
            long required = requiredBySubject.getOrDefault(subjectCode, 0L);
            if (required == 0L) {
                continue;
            }
            long capacity = capacityBySubject.getOrDefault(subjectCode, 0L);
            long shortage = Math.max(
                    excessBySubject.getOrDefault(subjectCode, 0L),
                    Math.max(0L, required - capacity)
            );
            if (shortage > 0L) {
                shortages.add(new SubjectShortage(
                        subjectCode,
                        subjectNames.get(subjectCode),
                        required,
                        capacity,
                        shortage,
                        teachersOverBySubject.getOrDefault(subjectCode, 0)
                ));
            }
        }
        shortages.sort(Comparator.comparing(SubjectShortage::subjectCode));
        return List.copyOf(shortages);
    }
}
