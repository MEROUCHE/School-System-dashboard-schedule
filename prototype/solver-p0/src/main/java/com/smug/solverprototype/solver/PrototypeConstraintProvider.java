package com.smug.solverprototype.solver;

import ai.timefold.solver.core.api.score.HardMediumSoftScore;
import ai.timefold.solver.core.api.score.stream.Constraint;
import ai.timefold.solver.core.api.score.stream.ConstraintFactory;
import ai.timefold.solver.core.api.score.stream.ConstraintProvider;
import com.smug.solverprototype.domain.Lesson;

/**
 * P0-1 smoke-only placeholder. No Section 7.3 rule is enforced or claimed here.
 * The only constraints below ask the solver to fill both planning variables so
 * the smoke run exercises assignment and can print a grid. They are not school
 * rules and carry no clash, room-type, availability or soft-rule logic.
 * Hard constraints H-01..H-08 and soft rules S-01..S-05 are implemented in P0-2.
 */
public class PrototypeConstraintProvider implements ConstraintProvider {

    @Override
    public Constraint[] defineConstraints(ConstraintFactory constraintFactory) {
        return new Constraint[]{
                constraintFactory.forEachIncludingUnassigned(Lesson.class)
                        .filter(lesson -> lesson.getTimeSlot() == null)
                        .penalize(HardMediumSoftScore.ONE_SOFT)
                        .asConstraint("P0-1 smoke only - lesson has no time slot"),
                constraintFactory.forEachIncludingUnassigned(Lesson.class)
                        .filter(lesson -> lesson.getRoom() == null)
                        .penalize(HardMediumSoftScore.ONE_SOFT)
                        .asConstraint("P0-1 smoke only - lesson has no room")
        };
    }
}
