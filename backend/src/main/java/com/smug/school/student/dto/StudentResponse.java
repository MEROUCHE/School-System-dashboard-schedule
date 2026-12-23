package com.smug.school.student.dto;

import java.time.LocalDate;

public record StudentResponse(
        Long id,
        String firstName,
        String lastName,
        LocalDate birthDate,
        String birthPlace,
        ActiveClassSummary activeClass
) {
    public record ActiveClassSummary(
            Long id,
            String name,
            Long academicYearId,
            String academicYearLabel
    ) {
    }
}
