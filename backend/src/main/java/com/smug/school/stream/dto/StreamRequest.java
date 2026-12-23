package com.smug.school.stream.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StreamRequest(
        @NotBlank @Size(max = 20) String code,
        @NotBlank @Size(max = 100) String name
) {
}
