package com.smug.solverprototype.scoring;

import ai.timefold.solver.core.api.score.HardMediumSoftScore;
import com.smug.solverprototype.domain.Lesson;
import com.smug.solverprototype.domain.SchoolClass;
import com.smug.solverprototype.domain.SolverSettings;
import com.smug.solverprototype.domain.Teacher;
import com.smug.solverprototype.domain.TimeSlot;
import com.smug.solverprototype.domain.TimetableSolution;
import com.smug.solverprototype.validation.HardRuleValidator;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
 * </ul>
 *
 * <p>The teacher weekly teaching limit is a hard rule (H-09), validated by
 * {@code HardRuleValidator}, not a soft measure. Medium score is -1 per lesson
 * that is not fully placed. The evaluator is intentionally independent of
 * Timefold's score calculation; tests compare its total with the solver's score.
 */
public final class ScoreEvaluator {

    private ScoreEvaluator() {
    }

    /** Hard-rule H-09 load check for one teacher, using their effective weekly limit. */
    public record TeacherWeeklyLoad(
            String teacherId,
            String teacherName,
            String subjectCode,
            int placedPeriods,
            int effectiveLimit,
            boolean override,
            int excess
    ) {
        public boolean violation() {
            return excess > 0;
        }
    }

    /** One day's empty periods strictly between the first and last placed lesson. */
    public record DayGap(int dayNo, String dayName, List<Integer> gapPeriods) {
        public DayGap {
            gapPeriods = List.copyOf(gapPeriods);
        }
    }

    /** S-01/S-02 detail for one class or one teacher. */
    public record ResourceGapDetail(
            String resourceId,
            String resourceName,
            long gapCount,
            long weightedPenalty,
            List<DayGap> days
    ) {
        public ResourceGapDetail {
            days = List.copyOf(days);
        }
    }

    /** S-04 detail: one class/subject/day with more than one placed occurrence. */
    public record RepeatedSubjectOccurrence(
            String classId,
            String className,
            String subjectCode,
            String subjectName,
            int dayNo,
            String dayName,
            int occurrenceCount,
            int repeatCount,
            List<Integer> periodNos,
            List<String> lessonIds,
            List<String> teacherIds,
            List<String> roomIds,
            long weightedPenalty
    ) {
        public RepeatedSubjectOccurrence {
            periodNos = List.copyOf(periodNos);
            lessonIds = List.copyOf(lessonIds);
            teacherIds = List.copyOf(teacherIds);
            roomIds = List.copyOf(roomIds);
        }
    }

    /**
     * S-03 detail: a placed heavy lesson after P1. "Late" means periodNo > 1,
     * the lessons that actually incur the (periodNo - 1) earliness penalty.
     */
    public record LateHeavyLesson(
            String lessonId,
            String classId,
            String className,
            String subjectCode,
            String subjectName,
            String teacherId,
            String teacherName,
            String roomId,
            int dayNo,
            String dayName,
            int periodNo,
            BigDecimal coefficient,
            long earlinessPenaltyUnits,
            long weightedPenalty
    ) {
    }

    public record SoftMeasures(
            long classGaps,
            long teacherGaps,
            long heavyEarliness,
            long subjectSpreadRepeats
    ) {
    }

    public record ScoreBreakdown(
            long classGapPenalty,
            long teacherGapPenalty,
            long heavySubjectPenalty,
            long subjectSpreadPenalty,
            long totalSoftPenalty
    ) {
    }

    public record ScoreReport(
            HardMediumSoftScore totalScore,
            HardRuleValidator.ValidationResult validation,
            SoftMeasures measures,
            ScoreBreakdown penalties,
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

        SoftMeasures measures = new SoftMeasures(
                classGaps,
                teacherGaps,
                heavyEarliness,
                subjectSpreadRepeats
        );
        long classGapPenalty = classGaps * settings.classGapWeight();
        long teacherGapPenalty = teacherGaps * settings.teacherGapWeight();
        long heavySubjectPenalty = heavyEarliness * settings.heavySubjectWeight();
        long subjectSpreadPenalty = subjectSpreadRepeats * settings.subjectSpreadWeight();
        ScoreBreakdown penalties = new ScoreBreakdown(
                classGapPenalty,
                teacherGapPenalty,
                heavySubjectPenalty,
                subjectSpreadPenalty,
                classGapPenalty + teacherGapPenalty + heavySubjectPenalty + subjectSpreadPenalty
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
                solution.getLessons().size(),
                placed.size(),
                (int) unplaced,
                unplaced == 0,
                validation.hardValid()
        );
    }

    /**
     * H-09 detail for every teacher: placed periods vs effective weekly limit
     * (per-teacher override or global setting). On a hard-valid timetable every
     * entry has {@code violation() == false}.
     */
    public static List<TeacherWeeklyLoad> teacherWeeklyLoads(TimetableSolution solution) {
        SolverSettings settings = solution.getSolverSettings();
        Map<String, Integer> placedByTeacher = new HashMap<>();
        for (Lesson lesson : solution.getLessons()) {
            if (lesson.isPlaced()) {
                placedByTeacher.merge(lesson.getTeacher().id(), 1, Integer::sum);
            }
        }
        List<TeacherWeeklyLoad> result = new ArrayList<>();
        List<Teacher> teachers = solution.getTeachers().stream()
                .sorted(Comparator.comparing(Teacher::id))
                .toList();
        for (Teacher teacher : teachers) {
            int placed = placedByTeacher.getOrDefault(teacher.id(), 0);
            int limit = settings.effectiveWeeklyLimit(teacher);
            result.add(new TeacherWeeklyLoad(
                    teacher.id(),
                    teacher.name(),
                    teacher.subjectCode(),
                    placed,
                    limit,
                    teacher.weeklyMaxHours() != null,
                    Math.max(0, placed - limit)
            ));
        }
        return List.copyOf(result);
    }

    /**
     * S-01 detail for every class (classes without gaps are kept with count 0).
     * On a hard-valid timetable the sum of gap counts equals
     * {@link ScoreReport#measures()}.{@code classGaps()}.
     */
    public static List<ResourceGapDetail> classGapDetails(TimetableSolution solution) {
        SolverSettings settings = solution.getSolverSettings();
        List<ResourceGapDetail> details = new ArrayList<>();
        List<SchoolClass> classes = solution.getClasses().stream()
                .sorted(Comparator.comparing(SchoolClass::id))
                .toList();
        for (SchoolClass schoolClass : classes) {
            List<Lesson> placed = solution.getLessons().stream()
                    .filter(Lesson::isPlaced)
                    .filter(lesson -> lesson.getSchoolClass().id().equals(schoolClass.id()))
                    .toList();
            List<DayGap> days = dayGaps(solution, placed);
            long gapCount = days.stream().mapToLong(day -> day.gapPeriods().size()).sum();
            details.add(new ResourceGapDetail(
                    schoolClass.id(),
                    schoolClass.name(),
                    gapCount,
                    gapCount * settings.classGapWeight(),
                    days
            ));
        }
        return List.copyOf(details);
    }

    /**
     * S-02 detail for every teacher (teachers without gaps are kept with count 0).
     * On a hard-valid timetable the sum of gap counts equals
     * {@link ScoreReport#measures()}.{@code teacherGaps()}.
     */
    public static List<ResourceGapDetail> teacherGapDetails(TimetableSolution solution) {
        SolverSettings settings = solution.getSolverSettings();
        List<ResourceGapDetail> details = new ArrayList<>();
        List<Teacher> teachers = solution.getTeachers().stream()
                .sorted(Comparator.comparing(Teacher::id))
                .toList();
        for (Teacher teacher : teachers) {
            List<Lesson> placed = solution.getLessons().stream()
                    .filter(Lesson::isPlaced)
                    .filter(lesson -> lesson.getTeacher().id().equals(teacher.id()))
                    .toList();
            List<DayGap> days = dayGaps(solution, placed);
            long gapCount = days.stream().mapToLong(day -> day.gapPeriods().size()).sum();
            details.add(new ResourceGapDetail(
                    teacher.id(),
                    teacher.name(),
                    gapCount,
                    gapCount * settings.teacherGapWeight(),
                    days
            ));
        }
        return List.copyOf(details);
    }

    /** S-04 detail: repeated class/subject occurrences within one day. */
    public static List<RepeatedSubjectOccurrence> repeatedSubjectsInDay(TimetableSolution solution) {
        SolverSettings settings = solution.getSolverSettings();
        Map<ClassSubjectDay, List<Lesson>> grouped = new HashMap<>();
        for (Lesson lesson : solution.getLessons()) {
            if (!lesson.isPlaced()) {
                continue;
            }
            ClassSubjectDay key = new ClassSubjectDay(
                    lesson.getSchoolClass().id(),
                    lesson.getSubject().code(),
                    lesson.getTimeSlot().dayNo()
            );
            grouped.computeIfAbsent(key, ignored -> new ArrayList<>()).add(lesson);
        }

        List<RepeatedSubjectOccurrence> result = new ArrayList<>();
        for (Map.Entry<ClassSubjectDay, List<Lesson>> entry : grouped.entrySet()) {
            List<Lesson> lessons = entry.getValue();
            if (lessons.size() <= 1) {
                continue;
            }
            lessons = lessons.stream()
                    .sorted(Comparator.comparingInt((Lesson lesson) -> lesson.getTimeSlot().periodNo())
                            .thenComparing(Lesson::getId))
                    .toList();
            Lesson first = lessons.get(0);
            int repeatCount = lessons.size() - 1;
            List<Integer> periods = lessons.stream()
                    .map(lesson -> lesson.getTimeSlot().periodNo())
                    .toList();
            List<String> lessonIds = lessons.stream().map(Lesson::getId).toList();
            List<String> teacherIds = lessons.stream()
                    .map(lesson -> lesson.getTeacher().id())
                    .distinct()
                    .sorted()
                    .toList();
            List<String> roomIds = lessons.stream()
                    .map(lesson -> lesson.getRoom().id())
                    .distinct()
                    .sorted()
                    .toList();
            int dayNo = first.getTimeSlot().dayNo();
            result.add(new RepeatedSubjectOccurrence(
                    first.getSchoolClass().id(),
                    first.getSchoolClass().name(),
                    first.getSubject().code(),
                    first.getSubject().name(),
                    dayNo,
                    dayName(solution, dayNo),
                    lessons.size(),
                    repeatCount,
                    periods,
                    lessonIds,
                    teacherIds,
                    roomIds,
                    repeatCount * settings.subjectSpreadWeight()
            ));
        }
        result.sort(Comparator.comparing(RepeatedSubjectOccurrence::classId)
                .thenComparingInt(RepeatedSubjectOccurrence::dayNo)
                .thenComparing(RepeatedSubjectOccurrence::subjectCode));
        return List.copyOf(result);
    }

    /**
     * S-03 detail: heavy lessons (coefficient strictly above threshold) placed
     * after P1. Sorted by day, latest period first, then class and lesson id.
     */
    public static List<LateHeavyLesson> lateHeavyLessons(TimetableSolution solution) {
        SolverSettings settings = solution.getSolverSettings();
        List<LateHeavyLesson> result = new ArrayList<>();
        for (Lesson lesson : solution.getLessons()) {
            if (!lesson.isPlaced() || !settings.isHeavy(lesson.getCoefficient())) {
                continue;
            }
            TimeSlot slot = lesson.getTimeSlot();
            if (slot.periodNo() <= 1) {
                continue;
            }
            long units = slot.periodNo() - 1L;
            int dayNo = slot.dayNo();
            result.add(new LateHeavyLesson(
                    lesson.getId(),
                    lesson.getSchoolClass().id(),
                    lesson.getSchoolClass().name(),
                    lesson.getSubject().code(),
                    lesson.getSubject().name(),
                    lesson.getTeacher().id(),
                    lesson.getTeacher().name(),
                    lesson.getRoom().id(),
                    dayNo,
                    dayName(solution, dayNo),
                    slot.periodNo(),
                    lesson.getCoefficient(),
                    units,
                    units * settings.heavySubjectWeight()
            ));
        }
        result.sort(Comparator.comparingInt(LateHeavyLesson::dayNo)
                .thenComparing(Comparator.comparingInt(LateHeavyLesson::periodNo).reversed())
                .thenComparing(LateHeavyLesson::classId)
                .thenComparing(LateHeavyLesson::lessonId));
        return List.copyOf(result);
    }

    private record ClassSubjectDay(String classId, String subjectCode, int dayNo) {
    }

    private static List<DayGap> dayGaps(TimetableSolution solution, List<Lesson> placed) {
        Map<Integer, List<Integer>> periodsByDay = new TreeMap<>();
        for (Lesson lesson : placed) {
            periodsByDay.computeIfAbsent(lesson.getTimeSlot().dayNo(), ignored -> new ArrayList<>())
                    .add(lesson.getTimeSlot().periodNo());
        }
        List<DayGap> days = new ArrayList<>();
        for (Map.Entry<Integer, List<Integer>> entry : periodsByDay.entrySet()) {
            List<Integer> gapPeriods = gapPeriods(entry.getValue());
            if (!gapPeriods.isEmpty()) {
                days.add(new DayGap(entry.getKey(), dayName(solution, entry.getKey()), gapPeriods));
            }
        }
        return List.copyOf(days);
    }

    private static List<Integer> gapPeriods(List<Integer> periods) {
        if (periods.isEmpty()) {
            return List.of();
        }
        int min = periods.stream().mapToInt(Integer::intValue).min().orElseThrow();
        int max = periods.stream().mapToInt(Integer::intValue).max().orElseThrow();
        Set<Integer> occupied = new HashSet<>(periods);
        List<Integer> gaps = new ArrayList<>();
        for (int period = min; period <= max; period++) {
            if (!occupied.contains(period)) {
                gaps.add(period);
            }
        }
        return List.copyOf(gaps);
    }

    private static String dayName(TimetableSolution solution, int dayNo) {
        return solution.getTimeSlots().stream()
                .filter(slot -> slot.dayNo() == dayNo)
                .map(TimeSlot::dayName)
                .findFirst()
                .orElse("Day" + dayNo);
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
