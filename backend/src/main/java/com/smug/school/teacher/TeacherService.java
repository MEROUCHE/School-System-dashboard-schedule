package com.smug.school.teacher;

import com.smug.school.academicyear.AcademicYearService;
import com.smug.school.common.BadRequestException;
import com.smug.school.common.ConflictException;
import com.smug.school.common.NotFoundException;
import com.smug.school.common.PageResponse;
import com.smug.school.subject.Subject;
import com.smug.school.subject.SubjectService;
import com.smug.school.teacher.dto.TeacherMapper;
import com.smug.school.teacher.dto.TeacherRequest;
import com.smug.school.teacher.dto.TeacherResponse;
import com.smug.school.teachingassignment.TeachingAssignmentRepository;
import com.smug.school.teachingassignment.dto.TeachingAssignmentMapper;
import com.smug.school.teachingassignment.dto.TeachingAssignmentResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class TeacherService {

    private final TeacherRepository repository;
    private final TeacherMapper mapper;
    private final SubjectService subjectService;
    private final TeachingAssignmentRepository teachingAssignmentRepository;
    private final TeachingAssignmentMapper teachingAssignmentMapper;
    private final AcademicYearService academicYearService;

    public TeacherService(
            TeacherRepository repository,
            TeacherMapper mapper,
            SubjectService subjectService,
            TeachingAssignmentRepository teachingAssignmentRepository,
            TeachingAssignmentMapper teachingAssignmentMapper,
            AcademicYearService academicYearService
    ) {
        this.repository = repository;
        this.mapper = mapper;
        this.subjectService = subjectService;
        this.teachingAssignmentRepository = teachingAssignmentRepository;
        this.teachingAssignmentMapper = teachingAssignmentMapper;
        this.academicYearService = academicYearService;
    }

    public PageResponse<TeacherResponse> findAll(Long subjectId, Long academicYearId, Pageable pageable) {
        Page<Teacher> page = repository.findByFilters(subjectId, pageable);
        Long effectiveYearId = academicYearService.resolveEffectiveYearId(academicYearId);
        Map<Long, TeacherLoad> loads = loadTeacherLoads(
                page.getContent().stream().map(Teacher::getId).toList(),
                effectiveYearId
        );
        return PageResponse.from(page.map(teacher -> {
            TeacherLoad load = loads.getOrDefault(teacher.getId(), TeacherLoad.ZERO);
            return mapper.toResponse(teacher, load.weeklyHours(), load.classesCount());
        }));
    }

    public TeacherResponse findById(Long id) {
        Teacher entity = getOrThrow(id);
        TeacherLoad load = loadTeacherLoad(id, null);
        return mapper.toResponse(entity, load.weeklyHours(), load.classesCount());
    }

    @Transactional
    public TeacherResponse create(TeacherRequest request) {
        validateEmail(request.email(), null);
        validateMaxHours(request.maxHoursPerDay());
        Subject subject = subjectService.getOrThrow(request.subjectId());

        Teacher entity = new Teacher();
        entity.setFirstName(request.firstName().trim());
        entity.setLastName(request.lastName().trim());
        entity.setEmail(request.email() != null && !request.email().isBlank() ? request.email().trim() : null);
        entity.setSubject(subject);
        entity.setMaxHoursPerDay(request.maxHoursPerDay());

        return mapper.toResponse(repository.save(entity), 0, 0);
    }

    @Transactional
    public TeacherResponse update(Long id, TeacherRequest request) {
        Teacher entity = getOrThrow(id);
        validateEmail(request.email(), id);
        validateMaxHours(request.maxHoursPerDay());

        // BR-12: Changing subject is refused if teacher has assignments
        Subject newSubject = subjectService.getOrThrow(request.subjectId());
        if (!entity.getSubject().getId().equals(newSubject.getId())) {
            if (repository.hasTeachingAssignments(id)) {
                throw new ConflictException(
                        "Cannot change subject: teacher already has teaching assignments");
            }
        }

        entity.setFirstName(request.firstName().trim());
        entity.setLastName(request.lastName().trim());
        entity.setEmail(request.email() != null && !request.email().isBlank() ? request.email().trim() : null);
        entity.setSubject(newSubject);
        entity.setMaxHoursPerDay(request.maxHoursPerDay());

        Teacher saved = repository.save(entity);
        TeacherLoad load = loadTeacherLoad(id, null);
        return mapper.toResponse(saved, load.weeklyHours(), load.classesCount());
    }

    public List<TeachingAssignmentResponse> getAssignments(Long id) {
        getOrThrow(id);
        return teachingAssignmentRepository
                .findByTeacherIdOrderBySchoolClassAcademicYearStartDateDescSchoolClassNameAsc(id)
                .stream()
                .map(teachingAssignmentMapper::toResponse)
                .toList();
    }

    @Transactional
    public void delete(Long id) {
        Teacher entity = getOrThrow(id);
        if (teachingAssignmentRepository.existsByTeacherId(id)) {
            throw new ConflictException("Cannot delete teacher: teacher has existing teaching assignments");
        }
        repository.delete(entity);
    }

    public Teacher getOrThrow(Long id) {
        return repository.findWithSubjectById(id)
                .orElseThrow(() -> new NotFoundException("Teacher not found with id: " + id));
    }

    private void validateEmail(String email, Long excludeId) {
        if (email == null || email.isBlank()) return;
        String trimmed = email.trim();
        if (excludeId == null) {
            if (repository.existsByEmail(trimmed)) {
                throw new ConflictException("Teacher with email '" + trimmed + "' already exists");
            }
        } else {
            if (repository.existsByEmailAndIdNot(trimmed, excludeId)) {
                throw new ConflictException("Teacher with email '" + trimmed + "' already exists");
            }
        }
    }

    private void validateMaxHours(Short maxHoursPerDay) {
        if (maxHoursPerDay != null && (maxHoursPerDay < 1 || maxHoursPerDay > 7)) {
            throw new BadRequestException("Max hours per day must be between 1 and 7");
        }
    }

    private TeacherLoad loadTeacherLoad(Long teacherId, Long academicYearId) {
        Long effectiveYearId = academicYearService.resolveEffectiveYearId(academicYearId);
        return loadTeacherLoads(List.of(teacherId), effectiveYearId)
                .getOrDefault(teacherId, TeacherLoad.ZERO);
    }

    private Map<Long, TeacherLoad> loadTeacherLoads(Collection<Long> teacherIds, Long academicYearId) {
        if (teacherIds.isEmpty() || academicYearId == null) {
            return Map.of();
        }
        List<Object[]> rows = teachingAssignmentRepository.findTeacherLoadsByAcademicYear(
                teacherIds,
                academicYearId
        );
        Map<Long, TeacherLoad> result = new HashMap<>();
        for (Object[] row : rows) {
            Long teacherId = ((Number) row[0]).longValue();
            int classesCount = ((Number) row[1]).intValue();
            int weeklyHours = row[2] == null ? 0 : ((Number) row[2]).intValue();
            result.put(teacherId, new TeacherLoad(weeklyHours, classesCount));
        }
        return result;
    }

    private record TeacherLoad(int weeklyHours, int classesCount) {
        private static final TeacherLoad ZERO = new TeacherLoad(0, 0);
    }
}
