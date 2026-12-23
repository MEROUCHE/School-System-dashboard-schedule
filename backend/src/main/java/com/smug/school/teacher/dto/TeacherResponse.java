package com.smug.school.teacher.dto;

public record TeacherResponse(
        Long id,
        String firstName,
        String lastName,
        String email,
        SubjectSummary subject,
        Short maxHoursPerDay,
        int weeklyHours,
        int classesCount
) {
    public record SubjectSummary(Long id, String code, String name) {
    }
}
