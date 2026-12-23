package com.smug.school.staffing;

import com.smug.school.academicyear.AcademicYear;
import com.smug.school.academicyear.AcademicYearService;
import com.smug.school.curriculum.Curriculum;
import com.smug.school.curriculum.CurriculumRepository;
import com.smug.school.schoolclass.SchoolClass;
import com.smug.school.schoolclass.SchoolClassRepository;
import com.smug.school.staffing.dto.StaffingOverviewResponse;
import com.smug.school.staffing.dto.StaffingOverviewResponse.ClassStaffingOverview;
import com.smug.school.staffing.dto.StaffingOverviewResponse.SubjectSummary;
import com.smug.school.teachingassignment.TeachingAssignmentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class StaffingService {

    private final AcademicYearService academicYearService;
    private final SchoolClassRepository schoolClassRepository;
    private final CurriculumRepository curriculumRepository;
    private final TeachingAssignmentRepository teachingAssignmentRepository;

    public StaffingService(
            AcademicYearService academicYearService,
            SchoolClassRepository schoolClassRepository,
            CurriculumRepository curriculumRepository,
            TeachingAssignmentRepository teachingAssignmentRepository
    ) {
        this.academicYearService = academicYearService;
        this.schoolClassRepository = schoolClassRepository;
        this.curriculumRepository = curriculumRepository;
        this.teachingAssignmentRepository = teachingAssignmentRepository;
    }

    public StaffingOverviewResponse getOverview(Long academicYearId) {
        AcademicYear academicYear = academicYearService.resolveOrThrow(academicYearId);
        List<SchoolClass> classes = schoolClassRepository
                .findByAcademicYearIdOrderByNameAsc(academicYear.getId());

        Map<Long, Set<Long>> assignedSubjectsByClass = teachingAssignmentRepository
                .findByAcademicYearId(academicYear.getId())
                .stream()
                .collect(Collectors.groupingBy(
                        assignment -> assignment.getSchoolClass().getId(),
                        Collectors.mapping(
                                assignment -> assignment.getSubject().getId(),
                                Collectors.toSet()
                        )
                ));

        Map<String, List<Curriculum>> curriculumByLevelAndStream = new HashMap<>();
        List<ClassStaffingOverview> classOverviews = new ArrayList<>();
        int totalRequired = 0;
        int totalStaffed = 0;
        int totalMissing = 0;
        int fullyStaffedClasses = 0;
        int classesWithMissingTeachers = 0;

        for (SchoolClass schoolClass : classes) {
            String curriculumKey = schoolClass.getLevel().getId() + ":" + schoolClass.getStream().getId();
            List<Curriculum> curriculum = curriculumByLevelAndStream.computeIfAbsent(
                    curriculumKey,
                    key -> curriculumRepository.findByLevelIdAndStreamIdOrderBySubjectNameAsc(
                            schoolClass.getLevel().getId(),
                            schoolClass.getStream().getId()
                    )
            );
            Set<Long> assignedSubjectIds = assignedSubjectsByClass.getOrDefault(schoolClass.getId(), Set.of());
            List<SubjectSummary> missingSubjects = new ArrayList<>();
            int staffedSubjects = 0;

            for (Curriculum item : curriculum) {
                if (assignedSubjectIds.contains(item.getSubject().getId())) {
                    staffedSubjects++;
                } else {
                    missingSubjects.add(new SubjectSummary(
                            item.getSubject().getId(),
                            item.getSubject().getCode(),
                            item.getSubject().getName()
                    ));
                }
            }

            int requiredSubjects = curriculum.size();
            int missingCount = missingSubjects.size();
            boolean fullyStaffed = requiredSubjects > 0 && missingCount == 0;
            if (fullyStaffed) {
                fullyStaffedClasses++;
            }
            if (missingCount > 0) {
                classesWithMissingTeachers++;
            }
            totalRequired += requiredSubjects;
            totalStaffed += staffedSubjects;
            totalMissing += missingCount;

            classOverviews.add(new ClassStaffingOverview(
                    schoolClass.getId(),
                    schoolClass.getName(),
                    schoolClass.getLevel().getName(),
                    schoolClass.getStream().getName(),
                    requiredSubjects,
                    staffedSubjects,
                    missingCount,
                    fullyStaffed,
                    List.copyOf(missingSubjects)
            ));
        }

        return new StaffingOverviewResponse(
                academicYear.getId(),
                academicYear.getLabel(),
                classes.size(),
                totalRequired,
                totalStaffed,
                totalMissing,
                fullyStaffedClasses,
                classesWithMissingTeachers,
                List.copyOf(classOverviews)
        );
    }
}
