package com.smug.school.room.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record RoomRequest(
        @NotBlank @Size(max = 50) String name,
        @NotNull @Positive Short capacity,
        @NotBlank @Size(max = 30) String roomType
) {
}
