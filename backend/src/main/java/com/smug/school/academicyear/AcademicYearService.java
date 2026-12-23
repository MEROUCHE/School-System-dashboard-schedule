package com.smug.school.academicyear;

import com.smug.school.academicyear.dto.AcademicYearMapper;
import com.smug.school.academicyear.dto.AcademicYearRequest;
import com.smug.school.academicyear.dto.AcademicYearResponse;
import com.smug.school.common.BadRequestException;
import com.smug.school.common.ConflictException;
import com.smug.school.common.NotFoundException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class AcademicYearService {

    private final AcademicYearRepository repository;
    private final AcademicYearMapper mapper;

    public AcademicYearService(AcademicYearRepository repository, AcademicYearMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    public List<AcademicYearResponse> findAll() {
        return repository.findAll(Sort.by(Sort.Direction.ASC, "startDate"))
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    public AcademicYearResponse findById(Long id) {
        return mapper.toResponse(getOrThrow(id));
    }

    @Transactional
    public AcademicYearResponse create(AcademicYearRequest request) {
        validateDates(request);
        String label = request.label().trim();
        if (repository.existsByLabel(label)) {
            throw new ConflictException("Academic year with label '" + label + "' already exists");
        }
        AcademicYear entity = new AcademicYear();
        mapper.updateEntity(entity, request);
        return mapper.toResponse(repository.save(entity));
    }

    @Transactional
    public AcademicYearResponse update(Long id, AcademicYearRequest request) {
        validateDates(request);
        AcademicYear entity = getOrThrow(id);
        String label = request.label().trim();
        if (repository.existsByLabelAndIdNot(label, id)) {
            throw new ConflictException("Academic year with label '" + label + "' already exists");
        }
        mapper.updateEntity(entity, request);
        return mapper.toResponse(repository.save(entity));
    }

    @Transactional
    public void delete(Long id) {
        AcademicYear entity = getOrThrow(id);
        repository.delete(entity);
    }

    public AcademicYear getOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Academic year not found with id: " + id));
    }

    public Long resolveEffectiveYearId(Long academicYearId) {
        if (academicYearId != null) {
            return getOrThrow(academicYearId).getId();
        }
        return repository.findFirstByOrderByStartDateDesc()
                .map(AcademicYear::getId)
                .orElse(null);
    }

    public AcademicYear resolveOrThrow(Long academicYearId) {
        if (academicYearId != null) {
            return getOrThrow(academicYearId);
        }
        return repository.findFirstByOrderByStartDateDesc()
                .orElseThrow(() -> new NotFoundException("No academic year found"));
    }

    private void validateDates(AcademicYearRequest request) {
        if (!request.endDate().isAfter(request.startDate())) {
            throw new BadRequestException("End date must be after start date");
        }
    }
}
