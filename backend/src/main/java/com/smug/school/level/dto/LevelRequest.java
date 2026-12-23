package com.smug.school.level.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record LevelRequest(
        @NotBlank @Size(max = 20) String name,
        @NotNull @Positive Integer orderNo
) {
}
