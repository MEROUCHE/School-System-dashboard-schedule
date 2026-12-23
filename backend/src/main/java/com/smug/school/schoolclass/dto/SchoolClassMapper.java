package com.smug.school.schoolclass.dto;

import com.smug.school.enrollment.Enrollment;
import com.smug.school.schoolclass.SchoolClass;
import com.smug.school.student.Student;
import org.springframework.stereotype.Component;

@Component
public class SchoolClassMapper {

    public SchoolClassResponse toResponse(SchoolClass entity) {
        SchoolClassResponse.RoomSummary roomSummary = entity.getHomeRoom() == null ? null
                : new SchoolClassResponse.RoomSummary(
                        entity.getHomeRoom().getId(),
                        entity.getHomeRoom().getName()
                );
        return new SchoolClassResponse(
                entity.getId(),
                entity.getName(),
                new SchoolClassResponse.LevelSummary(entity.getLevel().getId(), entity.getLevel().getName()),
                new SchoolClassResponse.StreamSummary(entity.getStream().getId(), entity.getStream().getCode(), entity.getStream().getName()),
                new SchoolClassResponse.AcademicYearSummary(entity.getAcademicYear().getId(), entity.getAcademicYear().getLabel()),
                roomSummary,
                entity.getCapacity()
        );
    }

    public ClassStudentResponse toClassStudentResponse(Enrollment enrollment) {
        Student student = enrollment.getStudent();
        return new ClassStudentResponse(
                enrollment.getId(),
                student.getId(),
                student.getFirstName(),
                student.getLastName(),
                student.getBirthDate(),
                student.getBirthPlace()
        );
    }
}
