package com.smug.solverprototype.domain;

/**
 * @param weeklyMaxHours optional approved overtime override for the hard
 *                       weekly teaching limit; {@code null} means the global
 *                       {@code SolverSettings.weeklyHoursLimit} applies.
 */
public record Teacher(
        String id,
        String name,
        String email,
        String subjectCode,
        Integer dailyMaxHours,
        Integer weeklyMaxHours
) {
}
