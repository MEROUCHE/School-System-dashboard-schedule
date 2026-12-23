package com.smug.school.enrollment;

import com.smug.school.common.ConflictException;
import com.smug.school.common.NotFoundException;
import com.smug.school.common.PageResponse;
import com.smug.school.enrollment.dto.EnrollmentMapper;
import com.smug.school.enrollment.dto.EnrollmentRequest;
import com.smug.school.enrollment.dto.EnrollmentResponse;
import com.smug.school.schoolclass.SchoolClass;
import com.smug.school.schoolclass.SchoolClassService;
import com.smug.school.student.Student;
import com.smug.school.student.StudentService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class EnrollmentService {

    private final EnrollmentRepository repository;
    private final EnrollmentMapper mapper;
    private final StudentService studentService;
    private final SchoolClassService schoolClassService;

    public EnrollmentService(
            EnrollmentRepository repository,
            EnrollmentMapper mapper,
            StudentService studentService,
            SchoolClassService schoolClassService
    ) {
        this.repository = repository;
        this.mapper = mapper;
        this.studentService = studentService;
        this.schoolClassService = schoolClassService;
    }

    public PageResponse<EnrollmentResponse> findAll(
            Long classId,
            Long studentId,
            EnrollmentStatus status,
            Pageable pageable
    ) {
        Page<Enrollment> page = (status == null)
                ? repository.findByClassAndStudent(classId, studentId, pageable)
                : repository.findByClassAndStudentAndStatus(classId, studentId, status, pageable);
        return PageResponse.from(page.map(mapper::toResponse));
    }

    public EnrollmentResponse findById(Long id) {
        Enrollment entity = repository.findWithDetailsById(id)
                .orElseThrow(() -> new NotFoundException("Enrollment not found with id: " + id));
        return mapper.toResponse(entity);
    }

    public List<EnrollmentResponse> findByStudentId(Long studentId) {
        studentService.getOrThrow(studentId);
        return repository.findByStudentIdOrderBySchoolClassAcademicYearStartDateDesc(studentId)
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    @Transactional
    public EnrollmentResponse create(EnrollmentRequest request) {
        Student student = studentService.getOrThrow(request.studentId());
        SchoolClass schoolClass = schoolClassService.getOrThrow(request.classId());
        EnrollmentStatus status = request.status() != null ? request.status() : EnrollmentStatus.ACTIVE;

        validateEnrollmentRules(student, schoolClass, status, null);

        Enrollment entity = new Enrollment();
        entity.setStudent(student);
        entity.setSchoolClass(schoolClass);
        entity.setStatus(status);

        return mapper.toResponse(repository.save(entity));
    }

    @Transactional
    public EnrollmentResponse update(Long id, EnrollmentRequest request) {
        Enrollment entity = repository.findWithDetailsById(id)
                .orElseThrow(() -> new NotFoundException("Enrollment not found with id: " + id));

        Student student = studentService.getOrThrow(request.studentId());
        SchoolClass schoolClass = schoolClassService.getOrThrow(request.classId());
        EnrollmentStatus status = request.status() != null ? request.status() : entity.getStatus();

        validateEnrollmentRules(student, schoolClass, status, id);

        entity.setStudent(student);
        entity.setSchoolClass(schoolClass);
        entity.setStatus(status);

        return mapper.toResponse(repository.save(entity));
    }

    @Transactional
    public void delete(Long id) {
        Enrollment entity = repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Enrollment not found with id: " + id));
        repository.delete(entity);
    }

    private void validateEnrollmentRules(
            Student student,
            SchoolClass schoolClass,
            EnrollmentStatus status,
            Long excludeId
    ) {
        // BR-4: A student cannot be enrolled twice in the same class
        boolean duplicateInClass = (excludeId == null)
                ? repository.existsByStudentIdAndSchoolClassId(student.getId(), schoolClass.getId())
                : repository.existsByStudentIdAndSchoolClassIdAndIdNot(student.getId(), schoolClass.getId(), excludeId);
        if (duplicateInClass) {
            throw new ConflictException("Student is already enrolled in this class");
        }

        if (status == EnrollmentStatus.ACTIVE) {
            Long academicYearId = schoolClass.getAcademicYear().getId();
            // BR-5: A student cannot have an active enrollment in two classes of the same academic year
            boolean activeInSameYear = (excludeId == null)
                    ? repository.existsByStudentIdAndSchoolClassAcademicYearIdAndStatus(
                            student.getId(), academicYearId, EnrollmentStatus.ACTIVE)
                    : repository.existsByStudentIdAndSchoolClassAcademicYearIdAndStatusAndIdNot(
                            student.getId(), academicYearId, EnrollmentStatus.ACTIVE, excludeId);
            if (activeInSameYear) {
                throw new ConflictException("Student already has an active enrollment in this academic year");
            }

            // BR-6: Active enrollments cannot exceed class capacity (if set)
            if (schoolClass.getCapacity() != null) {
                long activeCount = (excludeId == null)
                        ? repository.countBySchoolClassIdAndStatus(schoolClass.getId(), EnrollmentStatus.ACTIVE)
                        : repository.countBySchoolClassIdAndStatusAndIdNot(schoolClass.getId(), EnrollmentStatus.ACTIVE, excludeId);
                if (activeCount >= schoolClass.getCapacity()) {
                    throw new ConflictException("Class has reached its maximum capacity of " + schoolClass.getCapacity());
                }
            }
        }
    }
}
