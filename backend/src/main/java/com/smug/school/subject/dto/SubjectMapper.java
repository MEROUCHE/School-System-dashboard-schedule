package com.smug.school.subject.dto;

import com.smug.school.subject.Subject;
import org.springframework.stereotype.Component;

@Component
public class SubjectMapper {

    public SubjectResponse toResponse(Subject entity) {
        return new SubjectResponse(entity.getId(), entity.getCode(), entity.getName());
    }

    public void updateEntity(Subject entity, SubjectRequest request) {
        entity.setCode(request.code().trim());
        entity.setName(request.name().trim());
    }
}
