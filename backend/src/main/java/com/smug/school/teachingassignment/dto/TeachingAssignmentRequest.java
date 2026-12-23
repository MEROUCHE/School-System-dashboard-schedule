package com.smug.school.teachingassignment.dto;

import jakarta.validation.constraints.NotNull;

public record TeachingAssignmentRequest(
        @NotNull Long teacherId,
        @NotNull Long classId,
        @NotNull Long subjectId
) {
}
