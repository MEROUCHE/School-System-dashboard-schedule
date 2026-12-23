package com.smug.school.teacher.dto;

import jakarta.validation.constraints.*;

public record TeacherRequest(
        @NotBlank @Size(max = 100) String firstName,
        @NotBlank @Size(max = 100) String lastName,
        @Email @Size(max = 150) String email,
        @NotNull Long subjectId,
        @Min(1) @Max(7) Short maxHoursPerDay
) {
}
