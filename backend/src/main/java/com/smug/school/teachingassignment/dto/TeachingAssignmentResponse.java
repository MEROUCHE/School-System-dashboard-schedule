package com.smug.school.teachingassignment.dto;

public record TeachingAssignmentResponse(
        Long id,
        TeacherSummary teacher,
        ClassSummary schoolClass,
        SubjectSummary subject
) {
    public record TeacherSummary(Long id, String firstName, String lastName) {
    }

    public record ClassSummary(Long id, String name, Long academicYearId, String academicYearLabel) {
    }

    public record SubjectSummary(Long id, String code, String name) {
    }
}
