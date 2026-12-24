package com.smug.solverprototype.domain;

import java.math.BigDecimal;

/**
 * Configurable solver inputs. The values in the prototype dataset are fictional
 * placeholders from docs/design.md section 11, not defaults or school rules.
 */
public record SolverSettings(
        long classGapWeight,
        long teacherGapWeight,
        long heavySubjectWeight,
        long subjectSpreadWeight,
        long weeklyWarningWeight,
        int weeklyHoursWarningLimit,
        BigDecimal heavySubjectCoefficientThreshold,
        int solveTimeLimitSeconds
) {
    public boolean isHeavy(BigDecimal coefficient) {
        return coefficient.compareTo(heavySubjectCoefficientThreshold) > 0;
    }

    public SolverSettings withWeights(
            long classGapWeight,
            long teacherGapWeight,
            long heavySubjectWeight,
            long subjectSpreadWeight,
            long weeklyWarningWeight
    ) {
        return new SolverSettings(
                classGapWeight,
                teacherGapWeight,
                heavySubjectWeight,
                subjectSpreadWeight,
                weeklyWarningWeight,
                weeklyHoursWarningLimit,
                heavySubjectCoefficientThreshold,
                solveTimeLimitSeconds
        );
    }
}
