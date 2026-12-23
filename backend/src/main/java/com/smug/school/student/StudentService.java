package com.smug.school.student;

import com.smug.school.academicyear.AcademicYearService;
import com.smug.school.common.BadRequestException;
import com.smug.school.common.ConflictException;
import com.smug.school.common.NotFoundException;
import com.smug.school.common.PageResponse;
import com.smug.school.enrollment.Enrollment;
import com.smug.school.enrollment.EnrollmentRepository;
import com.smug.school.enrollment.EnrollmentStatus;
import com.smug.school.enrollment.dto.EnrollmentMapper;
import com.smug.school.enrollment.dto.EnrollmentResponse;
import com.smug.school.schoolclass.SchoolClass;
import com.smug.school.student.dto.StudentMapper;
import com.smug.school.student.dto.StudentRequest;
import com.smug.school.student.dto.StudentResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class StudentService {

    private final StudentRepository repository;
    private final StudentMapper mapper;
    private final EnrollmentRepository enrollmentRepository;
    private final EnrollmentMapper enrollmentMapper;
    private final AcademicYearService academicYearService;

    public StudentService(
            StudentRepository repository,
            StudentMapper mapper,
            EnrollmentRepository enrollmentRepository,
            EnrollmentMapper enrollmentMapper,
            AcademicYearService academicYearService
    ) {
        this.repository = repository;
        this.mapper = mapper;
        this.enrollmentRepository = enrollmentRepository;
        this.enrollmentMapper = enrollmentMapper;
        this.academicYearService = academicYearService;
    }

    public PageResponse<StudentResponse> findAll(
            String search,
            Long classId,
            EnrollmentStatus status,
            Long academicYearId,
            Pageable pageable
    ) {
        String normalizedSearch = (search != null && !search.isBlank()) ? search.trim() : null;
        Page<Student> page = repository.searchWithFilters(normalizedSearch, classId, status, pageable);
        Map<Long, StudentResponse.ActiveClassSummary> activeClasses = loadActiveClasses(
                page.getContent().stream().map(Student::getId).toList(),
                academicYearId
        );
        return PageResponse.from(page.map(student -> mapper.toResponse(student, activeClasses.get(student.getId()))));
    }

    public StudentResponse findById(Long id) {
        Student entity = getOrThrow(id);
        return mapper.toResponse(entity, loadActiveClass(id, null));
    }

    @Transactional
    public StudentResponse create(StudentRequest request) {
        validateBirthDate(request.birthDate());
        Student entity = new Student();
        mapper.updateEntity(entity, request);
        return mapper.toResponse(repository.save(entity));
    }

    @Transactional
    public StudentResponse update(Long id, StudentRequest request) {
        validateBirthDate(request.birthDate());
        Student entity = getOrThrow(id);
        mapper.updateEntity(entity, request);
        Student saved = repository.save(entity);
        return mapper.toResponse(saved, loadActiveClass(id, null));
    }

    public List<EnrollmentResponse> getEnrollments(Long id) {
        getOrThrow(id);
        return enrollmentRepository.findByStudentIdOrderBySchoolClassAcademicYearStartDateDesc(id)
                .stream()
                .map(enrollmentMapper::toResponse)
                .toList();
    }

    @Transactional
    public void delete(Long id) {
        Student entity = getOrThrow(id);
        if (enrollmentRepository.existsByStudentId(id)) {
            throw new ConflictException("Cannot delete student: student has existing enrollments");
        }
        repository.delete(entity);
    }

    public Student getOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Student not found with id: " + id));
    }

    private void validateBirthDate(LocalDate birthDate) {
        if (birthDate != null && birthDate.isAfter(LocalDate.now())) {
            throw new BadRequestException("Birth date cannot be in the future");
        }
    }

    private StudentResponse.ActiveClassSummary loadActiveClass(Long studentId, Long academicYearId) {
        return loadActiveClasses(List.of(studentId), academicYearId).get(studentId);
    }

    private Map<Long, StudentResponse.ActiveClassSummary> loadActiveClasses(
            Collection<Long> studentIds,
            Long academicYearId
    ) {
        if (studentIds.isEmpty()) {
            return Map.of();
        }
        Long effectiveYearId = academicYearService.resolveEffectiveYearId(academicYearId);
        if (effectiveYearId == null) {
            return Map.of();
        }
        List<Enrollment> enrollments = enrollmentRepository.findByStudentIdsAndStatusAndOptionalAcademicYear(
                studentIds,
                EnrollmentStatus.ACTIVE,
                effectiveYearId
        );
        Map<Long, StudentResponse.ActiveClassSummary> result = new HashMap<>();
        for (Enrollment enrollment : enrollments) {
            Long studentId = enrollment.getStudent().getId();
            if (result.containsKey(studentId)) {
                continue;
            }
            SchoolClass schoolClass = enrollment.getSchoolClass();
            result.put(studentId, new StudentResponse.ActiveClassSummary(
                    schoolClass.getId(),
                    schoolClass.getName(),
                    schoolClass.getAcademicYear().getId(),
                    schoolClass.getAcademicYear().getLabel()
            ));
        }
        return result;
    }
}
