package com.smug.school.academicyear.dto;

import com.smug.school.academicyear.AcademicYear;
import org.springframework.stereotype.Component;

@Component
public class AcademicYearMapper {

    public AcademicYearResponse toResponse(AcademicYear entity) {
        return new AcademicYearResponse(
                entity.getId(),
                entity.getLabel(),
                entity.getStartDate(),
                entity.getEndDate()
        );
    }

    public void updateEntity(AcademicYear entity, AcademicYearRequest request) {
        entity.setLabel(request.label().trim());
        entity.setStartDate(request.startDate());
        entity.setEndDate(request.endDate());
    }
}
