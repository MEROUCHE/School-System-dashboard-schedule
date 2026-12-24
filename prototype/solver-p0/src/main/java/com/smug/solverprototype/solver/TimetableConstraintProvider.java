package com.smug.solverprototype.solver;

import ai.timefold.solver.core.api.score.HardMediumSoftScore;
import ai.timefold.solver.core.api.score.stream.Constraint;
import ai.timefold.solver.core.api.score.stream.ConstraintFactory;
import ai.timefold.solver.core.api.score.stream.ConstraintProvider;
import ai.timefold.solver.core.api.score.stream.Joiners;
import com.smug.solverprototype.domain.Lesson;
import com.smug.solverprototype.domain.SolverSettings;
import com.smug.solverprototype.domain.TeacherUnavailability;

import java.util.List;

import static ai.timefold.solver.core.api.score.stream.ConstraintCollectors.count;
import static ai.timefold.solver.core.api.score.stream.ConstraintCollectors.toList;

/**
 * P0-2 experimental implementation of Section 7.3 hard rules H-01..H-09 and
 * soft rules S-01..S-04.
 *
 * <p>Score levels:
 * <ul>
 *   <li>hard: H-01..H-09 violations (must be zero for a publishable placement),
 *       including the hard teacher weekly limit (teacher override or global
 *       default 16 periods);</li>
 *   <li>medium: -1 per lesson that is not fully placed, so the solver maximises
 *       completeness before optimising soft rules;</li>
 *   <li>soft: weighted S-01..S-04 penalties with weights read from the
 *       solution's SolverSettings fact.</li>
 * </ul>
 *
 * <p>Soft measures are provisional experiment choices (design Q-04..Q-06) and
 * are mirrored by {@code ScoreEvaluator}. H-01 uses
 * {@code forEachIncludingUnassigned} because Timefold's plain {@code forEach}
 * skips lessons with a partially unassigned variable during construction.
 */
public class TimetableConstraintProvider implements ConstraintProvider {

    @Override
    public Constraint[] defineConstraints(ConstraintFactory factory) {
        return new Constraint[]{
                // Hard rules H-01..H-09: one hard penalty unit per violation unit.
                factory.forEachIncludingUnassigned(Lesson.class)
                        .filter(Lesson::isPartiallyPlaced)
                        .penalize(HardMediumSoftScore.ONE_HARD)
                        .asConstraint("H-01 placement consistency"),

                factory.forEach(Lesson.class)
                        .filter(Lesson::isPlaced)
                        .groupBy(lesson -> lesson.getSchoolClass().id(),
                                lesson -> lesson.getTimeSlot().id(),
                                count())
                        .filter((classId, slotId, count) -> count > 1)
                        .penalize(HardMediumSoftScore.ONE_HARD,
                                (classId, slotId, count) -> count - 1)
                        .asConstraint("H-02 class clash"),

                factory.forEach(Lesson.class)
                        .filter(Lesson::isPlaced)
                        .groupBy(lesson -> lesson.getTeacher().id(),
                                lesson -> lesson.getTimeSlot().id(),
                                count())
                        .filter((teacherId, slotId, count) -> count > 1)
                        .penalize(HardMediumSoftScore.ONE_HARD,
                                (teacherId, slotId, count) -> count - 1)
                        .asConstraint("H-03 teacher clash"),

                factory.forEach(Lesson.class)
                        .filter(Lesson::isPlaced)
                        .groupBy(lesson -> lesson.getRoom().id(),
                                lesson -> lesson.getTimeSlot().id(),
                                count())
                        .filter((roomId, slotId, count) -> count > 1)
                        .penalize(HardMediumSoftScore.ONE_HARD,
                                (roomId, slotId, count) -> count - 1)
                        .asConstraint("H-04 room clash"),

                factory.forEachIncludingUnassigned(Lesson.class)
                        .filter(lesson -> lesson.getTimeSlot() != null && !lesson.getTimeSlot().enabled())
                        .penalize(HardMediumSoftScore.ONE_HARD)
                        .asConstraint("H-05 enabled slots only"),

                factory.forEachIncludingUnassigned(Lesson.class)
                        .filter(lesson -> lesson.getTimeSlot() != null)
                        .ifExists(TeacherUnavailability.class,
                                Joiners.equal(lesson -> lesson.getTeacher().id(),
                                        unavailable -> unavailable.teacher().id()),
                                Joiners.equal(lesson -> lesson.getTimeSlot().id(),
                                        unavailable -> unavailable.timeSlot().id()))
                        .penalize(HardMediumSoftScore.ONE_HARD)
                        .asConstraint("H-06 teacher unavailability"),

                factory.forEach(Lesson.class)
                        .filter(Lesson::isPlaced)
                        .filter(lesson -> lesson.getRequiredRoomType() != null
                                ? !lesson.getRoom().roomType().equals(lesson.getRequiredRoomType())
                                : !lesson.getRoom().id().equals(lesson.getHomeRoom().id()))
                        .penalize(HardMediumSoftScore.ONE_HARD)
                        .asConstraint("H-07 room type or home room"),

                factory.forEach(Lesson.class)
                        .filter(Lesson::isPlaced)
                        .filter(lesson -> lesson.getTeacher().dailyMaxHours() != null)
                        .groupBy(lesson -> lesson.getTeacher(),
                                lesson -> lesson.getTimeSlot().dayNo(),
                                count())
                        .filter((teacher, dayNo, count) -> count > teacher.dailyMaxHours())
                        .penalize(HardMediumSoftScore.ONE_HARD,
                                (teacher, dayNo, count) -> count - teacher.dailyMaxHours())
                        .asConstraint("H-08 teacher daily limit"),

                factory.forEach(Lesson.class)
                        .filter(Lesson::isPlaced)
                        .groupBy(lesson -> lesson.getTeacher(), count())
                        .join(SolverSettings.class)
                        .filter((teacher, count, settings) ->
                                count > settings.effectiveWeeklyLimit(teacher))
                        .penalize(HardMediumSoftScore.ONE_HARD,
                                (teacher, count, settings) ->
                                        count - settings.effectiveWeeklyLimit(teacher))
                        .asConstraint("H-09 teacher weekly limit"),

                // Medium completeness objective: not fully placed.
                factory.forEachIncludingUnassigned(Lesson.class)
                        .filter(lesson -> !lesson.isPlaced())
                        .penalize(HardMediumSoftScore.ONE_MEDIUM)
                        .asConstraint("Completeness - unplaced lesson"),

                // Soft rules S-01..S-04.
                factory.forEach(Lesson.class)
                        .filter(Lesson::isPlaced)
                        .groupBy(lesson -> lesson.getSchoolClass().id(),
                                lesson -> lesson.getTimeSlot().dayNo(),
                                toList())
                        .filter((classId, dayNo, lessons) -> gaps(lessons) > 0)
                        .join(SolverSettings.class)
                        .penalize(HardMediumSoftScore.ONE_SOFT,
                                (classId, dayNo, lessons, settings) ->
                                        gaps(lessons) * settings.classGapWeight())
                        .asConstraint("S-01 class gaps"),

                factory.forEach(Lesson.class)
                        .filter(Lesson::isPlaced)
                        .groupBy(lesson -> lesson.getTeacher().id(),
                                lesson -> lesson.getTimeSlot().dayNo(),
                                toList())
                        .filter((teacherId, dayNo, lessons) -> gaps(lessons) > 0)
                        .join(SolverSettings.class)
                        .penalize(HardMediumSoftScore.ONE_SOFT,
                                (teacherId, dayNo, lessons, settings) ->
                                        gaps(lessons) * settings.teacherGapWeight())
                        .asConstraint("S-02 teacher gaps"),

                factory.forEach(Lesson.class)
                        .filter(Lesson::isPlaced)
                        .join(SolverSettings.class)
                        .filter((lesson, settings) -> settings.isHeavy(lesson.getCoefficient())
                                && lesson.getTimeSlot().periodNo() > 1)
                        .penalize(HardMediumSoftScore.ONE_SOFT,
                                (lesson, settings) -> (long) (lesson.getTimeSlot().periodNo() - 1)
                                        * settings.heavySubjectWeight())
                        .asConstraint("S-03 heavy subjects early"),

                factory.forEach(Lesson.class)
                        .filter(Lesson::isPlaced)
                        .groupBy(lesson -> lesson.getSchoolClass().id(),
                                lesson -> lesson.getSubject().code(),
                                lesson -> lesson.getTimeSlot().dayNo(),
                                count())
                        .filter((classId, subjectCode, dayNo, count) -> count > 1)
                        .map((classId, subjectCode, dayNo, count) -> count - 1L)
                        .join(SolverSettings.class)
                        .penalize(HardMediumSoftScore.ONE_SOFT,
                                (excess, settings) -> excess * settings.subjectSpreadWeight())
                        .asConstraint("S-04 spread subject hours")
        };
    }

    /** Empty periods strictly between the first and last placed lesson in one day. */
    static long gaps(List<Lesson> lessons) {
        if (lessons.isEmpty()) {
            return 0;
        }
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        for (Lesson lesson : lessons) {
            int period = lesson.getTimeSlot().periodNo();
            if (period < min) {
                min = period;
            }
            if (period > max) {
                max = period;
            }
        }
        return Math.max(0, (max - min + 1) - lessons.size());
    }
}
