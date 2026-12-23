package com.smug.school.student;

import com.smug.school.common.BadRequestException;
import com.smug.school.common.ConflictException;
import com.smug.school.common.NotFoundException;
import com.smug.school.common.PageResponse;
import com.smug.school.enrollment.EnrollmentRepository;
import com.smug.school.enrollment.dto.EnrollmentMapper;
import com.smug.school.enrollment.dto.EnrollmentResponse;
import com.smug.school.student.dto.StudentMapper;
import com.smug.school.student.dto.StudentRequest;
import com.smug.school.student.dto.StudentResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class StudentService {

    private final StudentRepository repository;
    private final StudentMapper mapper;
    private final EnrollmentRepository enrollmentRepository;
    private final EnrollmentMapper enrollmentMapper;

    public StudentService(
            StudentRepository repository,
            StudentMapper mapper,
            EnrollmentRepository enrollmentRepository,
            EnrollmentMapper enrollmentMapper
    ) {
        this.repository = repository;
        this.mapper = mapper;
        this.enrollmentRepository = enrollmentRepository;
        this.enrollmentMapper = enrollmentMapper;
    }

    public PageResponse<StudentResponse> findAll(String search, Pageable pageable) {
        String normalizedSearch = (search != null && !search.isBlank()) ? search.trim() : null;
        Page<Student> page = (normalizedSearch == null)
                ? repository.findAll(pageable)
                : repository.search(normalizedSearch, pageable);
        return PageResponse.from(page.map(mapper::toResponse));
    }

    public StudentResponse findById(Long id) {
        return mapper.toResponse(getOrThrow(id));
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
        return mapper.toResponse(repository.save(entity));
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
}
