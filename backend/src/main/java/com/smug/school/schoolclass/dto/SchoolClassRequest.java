package com.smug.school.schoolclass.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record SchoolClassRequest(
        @NotBlank @Size(max = 50) String name,
        @NotNull Long levelId,
        @NotNull Long streamId,
        @NotNull Long academicYearId,
        Long homeRoomId,
        @Positive Short capacity
) {
}
