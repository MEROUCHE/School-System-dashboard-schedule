package com.smug.solverprototype.domain;

import java.math.BigDecimal;

/**
 * Configurable solver inputs. The values in the prototype dataset are fictional
 * placeholders from docs/design.md section 11, not defaults or school rules.
 *
 * <p>{@code weeklyHoursLimit} is the global hard weekly teaching limit
 * (default 16 periods per week). A teacher may carry an optional approved
 * overtime override in {@link Teacher#weeklyMaxHours()}.
 */
public record SolverSettings(
        long classGapWeight,
        long teacherGapWeight,
        long heavySubjectWeight,
        long subjectSpreadWeight,
        int weeklyHoursLimit,
        BigDecimal heavySubjectCoefficientThreshold,
        int solveTimeLimitSeconds
) {
    public static final int DEFAULT_WEEKLY_HOURS_LIMIT = 16;

    public boolean isHeavy(BigDecimal coefficient) {
        return coefficient.compareTo(heavySubjectCoefficientThreshold) > 0;
    }

    /** The weekly hard limit that applies to one teacher: override or global. */
    public int effectiveWeeklyLimit(Teacher teacher) {
        return teacher.weeklyMaxHours() != null ? teacher.weeklyMaxHours() : weeklyHoursLimit;
    }

    public SolverSettings withWeights(
            long classGapWeight,
            long teacherGapWeight,
            long heavySubjectWeight,
            long subjectSpreadWeight
    ) {
        return new SolverSettings(
                classGapWeight,
                teacherGapWeight,
                heavySubjectWeight,
                subjectSpreadWeight,
                weeklyHoursLimit,
                heavySubjectCoefficientThreshold,
                solveTimeLimitSeconds
        );
    }

    public SolverSettings withWeeklyHoursLimit(int weeklyHoursLimit) {
        return new SolverSettings(
                classGapWeight,
                teacherGapWeight,
                heavySubjectWeight,
                subjectSpreadWeight,
                weeklyHoursLimit,
                heavySubjectCoefficientThreshold,
                solveTimeLimitSeconds
        );
    }
}
