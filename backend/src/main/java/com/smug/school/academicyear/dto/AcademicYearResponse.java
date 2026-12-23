package com.smug.school.academicyear.dto;

import java.time.LocalDate;

public record AcademicYearResponse(
        Long id,
        String label,
        LocalDate startDate,
        LocalDate endDate
) {
}
