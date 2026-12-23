package com.smug.school.room;

import com.smug.school.common.ConflictException;
import com.smug.school.common.NotFoundException;
import com.smug.school.room.dto.RoomMapper;
import com.smug.school.room.dto.RoomRequest;
import com.smug.school.room.dto.RoomResponse;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class RoomService {

    private final RoomRepository repository;
    private final RoomMapper mapper;

    public RoomService(RoomRepository repository, RoomMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    public List<RoomResponse> findAll() {
        return repository.findAll(Sort.by(Sort.Direction.ASC, "name"))
                .stream()
                .map(mapper::toResponse)
                .toList();
    }

    public RoomResponse findById(Long id) {
        return mapper.toResponse(getOrThrow(id));
    }

    @Transactional
    public RoomResponse create(RoomRequest request) {
        String name = request.name().trim();
        if (repository.existsByName(name)) {
            throw new ConflictException("Room with name '" + name + "' already exists");
        }
        Room entity = new Room();
        mapper.updateEntity(entity, request);
        return mapper.toResponse(repository.save(entity));
    }

    @Transactional
    public RoomResponse update(Long id, RoomRequest request) {
        Room entity = getOrThrow(id);
        String name = request.name().trim();
        if (repository.existsByNameAndIdNot(name, id)) {
            throw new ConflictException("Room with name '" + name + "' already exists");
        }
        mapper.updateEntity(entity, request);
        return mapper.toResponse(repository.save(entity));
    }

    @Transactional
    public void delete(Long id) {
        Room entity = getOrThrow(id);
        repository.delete(entity);
    }

    public Room getOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Room not found with id: " + id));
    }
}
