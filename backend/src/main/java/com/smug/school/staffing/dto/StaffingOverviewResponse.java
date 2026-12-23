package com.smug.school.staffing.dto;

import java.util.List;

public record StaffingOverviewResponse(
        Long academicYearId,
        String academicYearLabel,
        int classesCount,
        int requiredSubjectsCount,
        int staffedSubjectsCount,
        int missingSubjectsCount,
        int fullyStaffedClassesCount,
        int classesWithMissingTeachersCount,
        List<ClassStaffingOverview> classes
) {
    public record ClassStaffingOverview(
            Long id,
            String name,
            String levelName,
            String streamName,
            int requiredSubjectsCount,
            int staffedSubjectsCount,
            int missingSubjectsCount,
            boolean fullyStaffed,
            List<SubjectSummary> missingSubjects
    ) {
    }

    public record SubjectSummary(Long id, String code, String name) {
    }
}
