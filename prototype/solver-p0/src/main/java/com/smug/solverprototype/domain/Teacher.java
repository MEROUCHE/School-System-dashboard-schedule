package com.smug.solverprototype.domain;

public record Teacher(
        String id,
        String name,
        String email,
        String subjectCode,
        Integer dailyMaxHours
) {
}
