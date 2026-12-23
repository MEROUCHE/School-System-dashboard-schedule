package com.smug.school.teachingassignment.dto;

import com.smug.school.teachingassignment.TeachingAssignment;
import org.springframework.stereotype.Component;

@Component
public class TeachingAssignmentMapper {

    public TeachingAssignmentResponse toResponse(TeachingAssignment entity) {
        return new TeachingAssignmentResponse(
                entity.getId(),
                new TeachingAssignmentResponse.TeacherSummary(
                        entity.getTeacher().getId(),
                        entity.getTeacher().getFirstName(),
                        entity.getTeacher().getLastName()
                ),
                new TeachingAssignmentResponse.ClassSummary(
                        entity.getSchoolClass().getId(),
                        entity.getSchoolClass().getName(),
                        entity.getSchoolClass().getAcademicYear().getId(),
                        entity.getSchoolClass().getAcademicYear().getLabel()
                ),
                new TeachingAssignmentResponse.SubjectSummary(
                        entity.getSubject().getId(),
                        entity.getSubject().getCode(),
                        entity.getSubject().getName()
                )
        );
    }
}
