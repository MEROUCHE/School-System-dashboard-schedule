package com.smug.school.curriculum;

import com.smug.school.common.BadRequestException;
import com.smug.school.common.ConflictException;
import com.smug.school.common.NotFoundException;
import com.smug.school.common.PageResponse;
import com.smug.school.curriculum.dto.CurriculumMapper;
import com.smug.school.curriculum.dto.CurriculumRequest;
import com.smug.school.curriculum.dto.CurriculumResponse;
import com.smug.school.level.Level;
import com.smug.school.level.LevelService;
import com.smug.school.stream.Stream;
import com.smug.school.stream.StreamService;
import com.smug.school.subject.Subject;
import com.smug.school.subject.SubjectService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
@Transactional(readOnly = true)
public class CurriculumService {

    private final CurriculumRepository repository;
    private final CurriculumMapper mapper;
    private final LevelService levelService;
    private final StreamService streamService;
    private final SubjectService subjectService;

    public CurriculumService(
            CurriculumRepository repository,
            CurriculumMapper mapper,
            LevelService levelService,
            StreamService streamService,
            SubjectService subjectService
    ) {
        this.repository = repository;
        this.mapper = mapper;
        this.levelService = levelService;
        this.streamService = streamService;
        this.subjectService = subjectService;
    }

    public PageResponse<CurriculumResponse> findAll(Long levelId, Long streamId, Pageable pageable) {
        Page<CurriculumResponse> page = repository.findByFilters(levelId, streamId, pageable)
                .map(mapper::toResponse);
        return PageResponse.from(page);
    }

    public CurriculumResponse findById(Long id) {
        Curriculum entity = repository.findWithDetailsById(id)
                .orElseThrow(() -> new NotFoundException("Curriculum not found with id: " + id));
        return mapper.toResponse(entity);
    }

    @Transactional
    public CurriculumResponse create(CurriculumRequest request) {
        validateValues(request);
        if (repository.existsByLevelIdAndStreamIdAndSubjectId(request.levelId(), request.streamId(), request.subjectId())) {
            throw new ConflictException("Curriculum entry already exists for this level, stream and subject");
        }

        Level level = levelService.getOrThrow(request.levelId());
        Stream stream = streamService.getOrThrow(request.streamId());
        Subject subject = subjectService.getOrThrow(request.subjectId());

        Curriculum entity = new Curriculum();
        entity.setLevel(level);
        entity.setStream(stream);
        entity.setSubject(subject);
        entity.setCoefficient(request.coefficient());
        entity.setWeeklyHours(request.weeklyHours());

        return mapper.toResponse(repository.save(entity));
    }

    @Transactional
    public CurriculumResponse update(Long id, CurriculumRequest request) {
        validateValues(request);
        Curriculum entity = repository.findWithDetailsById(id)
                .orElseThrow(() -> new NotFoundException("Curriculum not found with id: " + id));

        if (repository.existsByLevelIdAndStreamIdAndSubjectIdAndIdNot(
                request.levelId(), request.streamId(), request.subjectId(), id)) {
            throw new ConflictException("Curriculum entry already exists for this level, stream and subject");
        }

        entity.setLevel(levelService.getOrThrow(request.levelId()));
        entity.setStream(streamService.getOrThrow(request.streamId()));
        entity.setSubject(subjectService.getOrThrow(request.subjectId()));
        entity.setCoefficient(request.coefficient());
        entity.setWeeklyHours(request.weeklyHours());

        return mapper.toResponse(repository.save(entity));
    }

    @Transactional
    public void delete(Long id) {
        Curriculum entity = repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Curriculum not found with id: " + id));
        repository.delete(entity);
    }

    private void validateValues(CurriculumRequest request) {
        if (request.coefficient().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Coefficient must be greater than 0");
        }
        if (request.weeklyHours() <= 0) {
            throw new BadRequestException("Weekly hours must be greater than 0");
        }
    }
}
