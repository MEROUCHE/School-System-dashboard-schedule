package com.smug.school.curriculum.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record CurriculumRequest(
        @NotNull Long levelId,
        @NotNull Long streamId,
        @NotNull Long subjectId,
        @NotNull @Positive @Digits(integer = 2, fraction = 1) BigDecimal coefficient,
        @NotNull @Positive Short weeklyHours
) {
}
