package com.smug.school.stream.dto;

import com.smug.school.stream.Stream;
import org.springframework.stereotype.Component;

@Component
public class StreamMapper {

    public StreamResponse toResponse(Stream entity) {
        return new StreamResponse(entity.getId(), entity.getCode(), entity.getName());
    }

    public void updateEntity(Stream entity, StreamRequest request) {
        entity.setCode(request.code().trim());
        entity.setName(request.name().trim());
    }
}
