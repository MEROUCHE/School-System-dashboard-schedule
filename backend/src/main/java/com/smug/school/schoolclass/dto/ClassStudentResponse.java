package com.smug.school.schoolclass.dto;

import java.time.LocalDate;

public record ClassStudentResponse(
        Long enrollmentId,
        Long id,
        String firstName,
        String lastName,
        LocalDate birthDate,
        String birthPlace
) {
}
