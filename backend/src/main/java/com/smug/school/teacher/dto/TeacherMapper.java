package com.smug.school.teacher.dto;

import com.smug.school.teacher.Teacher;
import org.springframework.stereotype.Component;

@Component
public class TeacherMapper {

    public TeacherResponse toResponse(Teacher entity) {
        return new TeacherResponse(
                entity.getId(),
                entity.getFirstName(),
                entity.getLastName(),
                entity.getEmail(),
                new TeacherResponse.SubjectSummary(
                        entity.getSubject().getId(),
                        entity.getSubject().getCode(),
                        entity.getSubject().getName()
                ),
                entity.getMaxHoursPerDay()
        );
    }
}
