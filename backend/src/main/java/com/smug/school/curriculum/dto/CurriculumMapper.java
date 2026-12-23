package com.smug.school.curriculum.dto;

import com.smug.school.curriculum.Curriculum;
import org.springframework.stereotype.Component;

@Component
public class CurriculumMapper {

    public CurriculumResponse toResponse(Curriculum entity) {
        return new CurriculumResponse(
                entity.getId(),
                new CurriculumResponse.LevelSummary(entity.getLevel().getId(), entity.getLevel().getName()),
                new CurriculumResponse.StreamSummary(entity.getStream().getId(), entity.getStream().getCode(), entity.getStream().getName()),
                new CurriculumResponse.SubjectSummary(entity.getSubject().getId(), entity.getSubject().getCode(), entity.getSubject().getName()),
                entity.getCoefficient(),
                entity.getWeeklyHours()
        );
    }
}
