package com.smug.school.schoolclass.dto;

import java.math.BigDecimal;

public record ClassStaffingItemResponse(
        Long assignmentId,
        SubjectSummary subject,
        BigDecimal coefficient,
        Short weeklyHours,
        TeacherSummary assignedTeacher
) {
    public record SubjectSummary(Long id, String code, String name) {
    }

    public record TeacherSummary(Long id, String firstName, String lastName) {
    }
}
