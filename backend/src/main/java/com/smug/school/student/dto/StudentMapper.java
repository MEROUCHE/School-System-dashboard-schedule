package com.smug.school.student.dto;

import com.smug.school.student.Student;
import org.springframework.stereotype.Component;

@Component
public class StudentMapper {

    public StudentResponse toResponse(Student entity) {
        return toResponse(entity, null);
    }

    public StudentResponse toResponse(Student entity, StudentResponse.ActiveClassSummary activeClass) {
        return new StudentResponse(
                entity.getId(),
                entity.getFirstName(),
                entity.getLastName(),
                entity.getBirthDate(),
                entity.getBirthPlace(),
                activeClass
        );
    }

    public void updateEntity(Student entity, StudentRequest request) {
        entity.setFirstName(request.firstName().trim());
        entity.setLastName(request.lastName().trim());
        entity.setBirthDate(request.birthDate());
        entity.setBirthPlace(request.birthPlace() != null && !request.birthPlace().isBlank()
                ? request.birthPlace().trim()
                : null);
    }
}
