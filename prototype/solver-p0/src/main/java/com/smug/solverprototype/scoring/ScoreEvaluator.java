package com.smug.solverprototype.scoring;

import ai.timefold.solver.core.api.score.HardMediumSoftScore;
import com.smug.solverprototype.domain.Lesson;
import com.smug.solverprototype.domain.SolverSettings;
import com.smug.solverprototype.domain.Teacher;
import com.smug.solverprototype.domain.TimeSlot;
import com.smug.solverprototype.domain.TimetableSolution;
import com.smug.solverprototype.validation.HardRuleValidator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Independent score breakdown and soft-rule evaluator for P0-2.
 *
 * <p>Provisional experimental measures (open in design Q-04..Q-06, to be
 * reviewed in P0-3):
 * <ul>
 *   <li>S-01 class gaps: empty periods strictly between the first and last
 *       placed lesson of a class on a day; before/after are not gaps; lunch is
 *       counted if it lies between placed periods.</li>
 *   <li>S-02 teacher gaps: the same measure across a teacher's placed lessons
 *       on a day, across all classes.</li>
 *   <li>S-03 heavy subjects early: for a heavy lesson (coefficient strictly
 *       greater than the threshold), penalty is periodNo - 1 (P1 = 0 .. P7 = 6).</li>
 *   <li>S-04 spread subject hours: per class-subject-day, penalty is
 *       occurrenceCount - 1 (repeated same-day occurrences).</li>
 *   <li>S-05 weekly limit warning: per teacher, penalty is
 *       (weeklyPeriods - warningLimit) * weeklyWarningWeight when strictly above
 *       the limit.</li>
 * </ul>
 *
 * <p>Medium score is -1 per lesson that is not fully placed. The evaluator is
 * intentionally independent of Timefold's score calculation; tests compare its
 * total with the solver's score.
 */
public final class ScoreEvaluator {

    private ScoreEvaluator() {
    }

    public record TeacherLoadWarning(
            String teacherId,
            String teacherName,
            int scheduledPeriods,
            int limit,
            int excess
    ) {
    }

    public record SoftMeasures(
            long classGaps,
            long teacherGaps,
            long heavyEarliness,
            long subjectSpreadRepeats,
            int teachersOverWeeklyLimit,
            int weeklyWarningExcessPeriods
    ) {
    }

    public record ScoreBreakdown(
            long classGapPenalty,
            long teacherGapPenalty,
            long heavySubjectPenalty,
            long subjectSpreadPenalty,
            long weeklyWarningPenalty,
            long totalSoftPenalty
    ) {
    }

    public record ScoreReport(
            HardMediumSoftScore totalScore,
            HardRuleValidator.ValidationResult validation,
            SoftMeasures measures,
            ScoreBreakdown penalties,
            List<TeacherLoadWarning> warnings,
            int totalLessons,
            int placedLessons,
            int unplacedLessons,
            boolean complete,
            boolean hardValid
    ) {
    }

    public static ScoreReport evaluate(TimetableSolution solution) {
        HardRuleValidator.ValidationResult validation = HardRuleValidator.validate(solution);
        SolverSettings settings = solution.getSolverSettings();
        List<Lesson> placed = solution.getLessons().stream()
                .filter(Lesson::isPlaced)
                .sorted(Comparator.comparing(Lesson::getId))
                .toList();

        long classGaps = classGaps(placed);
        long teacherGaps = teacherGaps(placed);
        long heavyEarliness = heavyEarliness(placed, settings);
        long subjectSpreadRepeats = subjectSpreadRepeats(placed);

        Map<String, Integer> weeklyLoad = new TreeMap<>();
        Map<String, Teacher> teachersById = new LinkedHashMap<>();
        for (Lesson lesson : placed) {
            weeklyLoad.merge(lesson.getTeacher().id(), 1, Integer::sum);
            teachersById.put(lesson.getTeacher().id(), lesson.getTeacher());
        }
        List<TeacherLoadWarning> warnings = new ArrayList<>();
        int weeklyWarningExcess = 0;
        for (Map.Entry<String, Integer> entry : weeklyLoad.entrySet()) {
            int count = entry.getValue();
            if (count > settings.weeklyHoursWarningLimit()) {
                Teacher teacher = teachersById.get(entry.getKey());
                int excess = count - settings.weeklyHoursWarningLimit();
                warnings.add(new TeacherLoadWarning(
                        teacher.id(),
                        teacher.name(),
                        count,
                        settings.weeklyHoursWarningLimit(),
                        excess
                ));
                weeklyWarningExcess += excess;
            }
        }
        warnings.sort(Comparator.comparing(TeacherLoadWarning::teacherId));

        SoftMeasures measures = new SoftMeasures(
                classGaps,
                teacherGaps,
                heavyEarliness,
                subjectSpreadRepeats,
                warnings.size(),
                weeklyWarningExcess
        );
        ScoreBreakdown penalties = new ScoreBreakdown(
                classGaps * settings.classGapWeight(),
                teacherGaps * settings.teacherGapWeight(),
                heavyEarliness * settings.heavySubjectWeight(),
                subjectSpreadRepeats * settings.subjectSpreadWeight(),
                weeklyWarningExcess * settings.weeklyWarningWeight(),
                classGaps * settings.classGapWeight()
                        + teacherGaps * settings.teacherGapWeight()
                        + heavyEarliness * settings.heavySubjectWeight()
                        + subjectSpreadRepeats * settings.subjectSpreadWeight()
                        + weeklyWarningExcess * settings.weeklyWarningWeight()
        );

        long unplaced = solution.getLessons().stream()
                .filter(lesson -> !lesson.isPlaced())
                .count();
        long hard = -validation.hardPenaltyUnits();
        long medium = -unplaced;
        long soft = -penalties.totalSoftPenalty();
        HardMediumSoftScore totalScore = HardMediumSoftScore.of(hard, medium, soft);

        return new ScoreReport(
                totalScore,
                validation,
                measures,
                penalties,
                List.copyOf(warnings),
                solution.getLessons().size(),
                placed.size(),
                (int) unplaced,
                unplaced == 0,
                validation.hardValid()
        );
    }

    private static long classGaps(List<Lesson> placed) {
        Map<String, Map<Integer, List<Integer>>> periods = new TreeMap<>();
        for (Lesson lesson : placed) {
            periods.computeIfAbsent(lesson.getSchoolClass().id(), ignored -> new TreeMap<>())
                    .computeIfAbsent(lesson.getTimeSlot().dayNo(), ignored -> new ArrayList<>())
                    .add(lesson.getTimeSlot().periodNo());
        }
        long gaps = 0;
        for (Map<Integer, List<Integer>> byDay : periods.values()) {
            for (List<Integer> dayPeriods : byDay.values()) {
                gaps += gaps(dayPeriods);
            }
        }
        return gaps;
    }

    private static long teacherGaps(List<Lesson> placed) {
        Map<String, Map<Integer, List<Integer>>> periods = new TreeMap<>();
        for (Lesson lesson : placed) {
            periods.computeIfAbsent(lesson.getTeacher().id(), ignored -> new TreeMap<>())
                    .computeIfAbsent(lesson.getTimeSlot().dayNo(), ignored -> new ArrayList<>())
                    .add(lesson.getTimeSlot().periodNo());
        }
        long gaps = 0;
        for (Map<Integer, List<Integer>> byDay : periods.values()) {
            for (List<Integer> dayPeriods : byDay.values()) {
                gaps += gaps(dayPeriods);
            }
        }
        return gaps;
    }

    private static long gaps(List<Integer> periods) {
        if (periods.isEmpty()) {
            return 0;
        }
        int min = periods.stream().mapToInt(Integer::intValue).min().orElseThrow();
        int max = periods.stream().mapToInt(Integer::intValue).max().orElseThrow();
        return Math.max(0, (max - min + 1) - periods.size());
    }

    private static long heavyEarliness(List<Lesson> placed, SolverSettings settings) {
        long total = 0;
        for (Lesson lesson : placed) {
            if (settings.isHeavy(lesson.getCoefficient())) {
                total += lesson.getTimeSlot().periodNo() - 1L;
            }
        }
        return total;
    }

    private static long subjectSpreadRepeats(List<Lesson> placed) {
        Map<String, Integer> counts = new TreeMap<>();
        for (Lesson lesson : placed) {
            String key = lesson.getSchoolClass().id() + "\u0000"
                    + lesson.getSubject().code() + "\u0000"
                    + lesson.getTimeSlot().dayNo();
            counts.merge(key, 1, Integer::sum);
        }
        long repeats = 0;
        for (int count : counts.values()) {
            if (count > 1) {
                repeats += count - 1L;
            }
        }
        return repeats;
    }
}
