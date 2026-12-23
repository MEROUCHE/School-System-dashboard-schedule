package com.smug.school.enrollment.dto;

import com.smug.school.enrollment.EnrollmentStatus;

public record EnrollmentResponse(
        Long id,
        StudentSummary student,
        ClassSummary schoolClass,
        EnrollmentStatus status
) {
    public record StudentSummary(Long id, String firstName, String lastName) {
    }

    public record ClassSummary(Long id, String name, Long academicYearId, String academicYearLabel) {
    }
}
