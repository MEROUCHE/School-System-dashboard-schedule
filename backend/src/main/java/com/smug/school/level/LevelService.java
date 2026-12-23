package com.smug.school.level;

import com.smug.school.common.ConflictException;
import com.smug.school.common.NotFoundException;
import com.smug.school.level.dto.LevelMapper;
import com.smug.school.level.dto.LevelRequest;
import com.smug.school.level.dto.LevelResponse;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;


import com.smug.school.schoolclass.SchoolClassRepository;

@Service
@Transactional(readOnly = true)
public class LevelService {

    private final LevelRepository repository;
    private final LevelMapper mapper;
    private final com.smug.school.schoolclass.SchoolClassRepository schoolClassRepository;

    public LevelService(LevelRepository repository, LevelMapper mapper, @Lazy SchoolClassRepository schoolClassRepository) {
        this.repository = repository;
        this.mapper = mapper;
        this.schoolClassRepository = schoolClassRepository;
    }

    public List<LevelResponse> findAll() {
        return repository.findAll(Sort.by(Sort.Direction.ASC, "orderNo"))
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    public LevelResponse findById(Long id) {
        return mapper.toResponse(getOrThrow(id));
    }

    @Transactional
    public LevelResponse create(LevelRequest request) {
        String name = request.name().trim();
        if (repository.existsByName(name)) {
            throw new ConflictException("Level with name '" + name + "' already exists");
        }
        if (repository.existsByOrderNo(request.orderNo())) {
            throw new ConflictException("Level with orderNo " + request.orderNo() + " already exists");
        }
        Level entity = new Level();
        mapper.updateEntity(entity, request);
        return mapper.toResponse(repository.save(entity));
    }

    @Transactional
    public LevelResponse update(Long id, LevelRequest request) {
        Level entity = getOrThrow(id);
        String name = request.name().trim();
        if (repository.existsByNameAndIdNot(name, id)) {
            throw new ConflictException("Level with name '" + name + "' already exists");
        }
        if (repository.existsByOrderNoAndIdNot(request.orderNo(), id)) {
            throw new ConflictException("Level with orderNo " + request.orderNo() + " already exists");
        }
        mapper.updateEntity(entity, request);
        return mapper.toResponse(repository.save(entity));
    }

    @Transactional
    public void delete(Long id) {
        Level entity = getOrThrow(id);
        if (schoolClassRepository.existsByLevelId(id)) {
            throw new ConflictException("Cannot delete level: it is referenced by one or more classes");
        }
        repository.delete(entity);
    }

    public Level getOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Level not found with id: " + id));
    }
}
