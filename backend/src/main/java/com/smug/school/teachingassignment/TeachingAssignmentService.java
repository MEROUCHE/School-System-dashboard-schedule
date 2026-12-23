package com.smug.school.teachingassignment;

import com.smug.school.common.BadRequestException;
import com.smug.school.common.ConflictException;
import com.smug.school.common.NotFoundException;
import com.smug.school.common.PageResponse;
import com.smug.school.curriculum.CurriculumRepository;
import com.smug.school.schoolclass.SchoolClass;
import com.smug.school.schoolclass.SchoolClassService;
import com.smug.school.subject.Subject;
import com.smug.school.subject.SubjectService;
import com.smug.school.teacher.Teacher;
import com.smug.school.teacher.TeacherService;
import com.smug.school.teachingassignment.dto.TeachingAssignmentMapper;
import com.smug.school.teachingassignment.dto.TeachingAssignmentRequest;
import com.smug.school.teachingassignment.dto.TeachingAssignmentResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TeachingAssignmentService {

    private final TeachingAssignmentRepository repository;
    private final TeachingAssignmentMapper mapper;
    private final TeacherService teacherService;
    private final SchoolClassService schoolClassService;
    private final SubjectService subjectService;
    private final CurriculumRepository curriculumRepository;

    public TeachingAssignmentService(
            TeachingAssignmentRepository repository,
            TeachingAssignmentMapper mapper,
            TeacherService teacherService,
            SchoolClassService schoolClassService,
            SubjectService subjectService,
            CurriculumRepository curriculumRepository
    ) {
        this.repository = repository;
        this.mapper = mapper;
        this.teacherService = teacherService;
        this.schoolClassService = schoolClassService;
        this.subjectService = subjectService;
        this.curriculumRepository = curriculumRepository;
    }

    public PageResponse<TeachingAssignmentResponse> findAll(Long classId, Long teacherId, Pageable pageable) {
        Page<TeachingAssignmentResponse> page = repository.findByFilters(classId, teacherId, pageable)
                .map(mapper::toResponse);
        return PageResponse.from(page);
    }

    public TeachingAssignmentResponse findById(Long id) {
        TeachingAssignment entity = repository.findWithDetailsById(id)
                .orElseThrow(() -> new NotFoundException("Teaching assignment not found with id: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public TeachingAssignmentResponse create(TeachingAssignmentRequest request) {
        Teacher teacher = teacherService.getOrThrow(request.teacherId());
        SchoolClass schoolClass = schoolClassService.getOrThrow(request.classId());
        Subject subject = subjectService.getOrThrow(request.subjectId());

        validateRules(teacher, schoolClass, subject, null);

        TeachingAssignment entity = new TeachingAssignment();
        entity.setTeacher(teacher);
        entity.setSchoolClass(schoolClass);
        entity.setSubject(subject);

        return mapper.toResponse(repository.save(entity));
    }

    @Transactional
    public TeachingAssignmentResponse update(Long id, TeachingAssignmentRequest request) {
        TeachingAssignment entity = repository.findWithDetailsById(id)
                .orElseThrow(() -> new NotFoundException("Teaching assignment not found with id: " + id));

        Teacher teacher = teacherService.getOrThrow(request.teacherId());
        SchoolClass schoolClass = schoolClassService.getOrThrow(request.classId());
        Subject subject = subjectService.getOrThrow(request.subjectId());

        validateRules(teacher, schoolClass, subject, id);

        entity.setTeacher(teacher);
        entity.setSchoolClass(schoolClass);
        entity.setSubject(subject);

        return mapper.toResponse(repository.save(entity));
    }

    @Transactional
    public void delete(Long id) {
        TeachingAssignment entity = repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Teaching assignment not found with id: " + id));
        repository.delete(entity);
    }

    private void validateRules(Teacher teacher, SchoolClass schoolClass, Subject subject, Long excludeId) {
        // BR-1: Assignment subject must equal the teacher's own subject
        if (!teacher.getSubject().getId().equals(subject.getId())) {
            throw new BadRequestException("Teacher does not specialize in subject '" + subject.getName() + "'");
        }

        // BR-2: At most one teacher per subject per class
        boolean duplicate = (excludeId == null)
                ? repository.existsBySchoolClassIdAndSubjectId(schoolClass.getId(), subject.getId())
                : repository.existsBySchoolClassIdAndSubjectIdAndIdNot(schoolClass.getId(), subject.getId(), excludeId);
        if (duplicate) {
            throw new ConflictException("A teacher is already assigned to this subject for this class");
        }

        // BR-3: Subject must belong to the curriculum for the class's level and stream
        boolean inCurriculum = curriculumRepository.existsByLevelIdAndStreamIdAndSubjectId(
                schoolClass.getLevel().getId(),
                schoolClass.getStream().getId(),
                subject.getId()
        );
        if (!inCurriculum) {
            throw new BadRequestException("Subject is not in the curriculum for this class's level and stream");
        }
    }
}
