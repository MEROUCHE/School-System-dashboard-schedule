package com.smug.school.schoolclass.dto;

public record SchoolClassResponse(
        Long id,
        String name,
        LevelSummary level,
        StreamSummary stream,
        AcademicYearSummary academicYear,
        RoomSummary homeRoom,
        Short capacity
) {
    public record LevelSummary(Long id, String name) {
    }

    public record StreamSummary(Long id, String code, String name) {
    }

    public record AcademicYearSummary(Long id, String label) {
    }

    public record RoomSummary(Long id, String name) {
    }
}
