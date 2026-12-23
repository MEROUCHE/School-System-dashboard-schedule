package com.smug.school.enrollment.dto;

import com.smug.school.enrollment.EnrollmentStatus;
import jakarta.validation.constraints.NotNull;

public record EnrollmentRequest(
        @NotNull Long studentId,
        @NotNull Long classId,
        EnrollmentStatus status
) {
}
