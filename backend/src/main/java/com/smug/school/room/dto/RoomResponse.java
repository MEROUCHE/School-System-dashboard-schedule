package com.smug.school.room.dto;

public record RoomResponse(
        Long id,
        String name,
        Short capacity,
        String roomType
) {
}
