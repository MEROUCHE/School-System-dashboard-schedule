package com.smug.school.curriculum.dto;

import java.math.BigDecimal;

public record CurriculumResponse(
        Long id,
        LevelSummary level,
        StreamSummary stream,
        SubjectSummary subject,
        BigDecimal coefficient,
        Short weeklyHours
) {
    public record LevelSummary(Long id, String name) {
    }

    public record StreamSummary(Long id, String code, String name) {
    }

    public record SubjectSummary(Long id, String code, String name) {
    }
}
