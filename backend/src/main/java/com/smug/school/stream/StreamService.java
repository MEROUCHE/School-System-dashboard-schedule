package com.smug.school.stream;

import com.smug.school.common.ConflictException;
import com.smug.school.common.NotFoundException;
import com.smug.school.stream.dto.StreamMapper;
import com.smug.school.stream.dto.StreamRequest;
import com.smug.school.stream.dto.StreamResponse;
import org.springframework.data.domain.Sort;
import com.smug.school.schoolclass.SchoolClassRepository;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


import java.util.List;

@Service
@Transactional(readOnly = true)
public class StreamService {

    private final StreamRepository repository;
    private final StreamMapper mapper;
    private final com.smug.school.schoolclass.SchoolClassRepository schoolClassRepository;

    public StreamService(StreamRepository repository, StreamMapper mapper, @Lazy SchoolClassRepository schoolClassRepository) {
        this.repository = repository;
        this.mapper = mapper;
        this.schoolClassRepository = schoolClassRepository;
    }

    public List<StreamResponse> findAll() {
        return repository.findAll(Sort.by(Sort.Direction.ASC, "code"))
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    public StreamResponse findById(Long id) {
        return mapper.toResponse(getOrThrow(id));
    }

    @Transactional
    public StreamResponse create(StreamRequest request) {
        String code = request.code().trim();
        if (repository.existsByCode(code)) {
            throw new ConflictException("Stream with code '" + code + "' already exists");
        }
        Stream entity = new Stream();
        mapper.updateEntity(entity, request);
        return mapper.toResponse(repository.save(entity));
    }

    @Transactional
    public StreamResponse update(Long id, StreamRequest request) {
        Stream entity = getOrThrow(id);
        String code = request.code().trim();
        if (repository.existsByCodeAndIdNot(code, id)) {
            throw new ConflictException("Stream with code '" + code + "' already exists");
        }
        mapper.updateEntity(entity, request);
        return mapper.toResponse(repository.save(entity));
    }

    @Transactional
    public void delete(Long id) {
        Stream entity = getOrThrow(id);
        repository.delete(entity);
    }

    public Stream getOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Stream not found with id: " + id));
    }
}
