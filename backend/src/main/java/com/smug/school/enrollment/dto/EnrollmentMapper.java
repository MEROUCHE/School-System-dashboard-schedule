package com.smug.school.enrollment.dto;

import com.smug.school.enrollment.Enrollment;
import org.springframework.stereotype.Component;

@Component
public class EnrollmentMapper {

    public EnrollmentResponse toResponse(Enrollment entity) {
        return new EnrollmentResponse(
                entity.getId(),
                new EnrollmentResponse.StudentSummary(
                        entity.getStudent().getId(),
                        entity.getStudent().getFirstName(),
                        entity.getStudent().getLastName()
                ),
                new EnrollmentResponse.ClassSummary(
                        entity.getSchoolClass().getId(),
                        entity.getSchoolClass().getName(),
                        entity.getSchoolClass().getAcademicYear().getId(),
                        entity.getSchoolClass().getAcademicYear().getLabel()
                ),
                entity.getStatus()
        );
    }
}
