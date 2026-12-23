package com.smug.school.schoolclass.dto;

public record ClassStaffingItemResponse(
        SubjectSummary subject,
        TeacherSummary assignedTeacher
) {
    public record SubjectSummary(Long id, String code, String name) {
    }

    public record TeacherSummary(Long id, String firstName, String lastName) {
    }
}
