package com.smug.school.subject;

import com.smug.school.common.ConflictException;
import com.smug.school.common.NotFoundException;
import com.smug.school.subject.dto.SubjectMapper;
import com.smug.school.subject.dto.SubjectRequest;
import com.smug.school.subject.dto.SubjectResponse;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class SubjectService {

    private final SubjectRepository repository;
    private final SubjectMapper mapper;

    public SubjectService(SubjectRepository repository, SubjectMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    public List<SubjectResponse> findAll() {
        return repository.findAll(Sort.by(Sort.Direction.ASC, "name"))
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    public SubjectResponse findById(Long id) {
        return mapper.toResponse(getOrThrow(id));
    }

    @Transactional
    public SubjectResponse create(SubjectRequest request) {
        String code = request.code().trim();
        if (repository.existsByCode(code)) {
            throw new ConflictException("Subject with code '" + code + "' already exists");
        }
        Subject entity = new Subject();
        mapper.updateEntity(entity, request);
        return mapper.toResponse(repository.save(entity));
    }

    @Transactional
    public SubjectResponse update(Long id, SubjectRequest request) {
        Subject entity = getOrThrow(id);
        String code = request.code().trim();
        if (repository.existsByCodeAndIdNot(code, id)) {
            throw new ConflictException("Subject with code '" + code + "' already exists");
        }
        mapper.updateEntity(entity, request);
        return mapper.toResponse(repository.save(entity));
    }

    @Transactional
    public void delete(Long id) {
        Subject entity = getOrThrow(id);
        repository.delete(entity);
    }

    public Subject getOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Subject not found with id: " + id));
    }
}
