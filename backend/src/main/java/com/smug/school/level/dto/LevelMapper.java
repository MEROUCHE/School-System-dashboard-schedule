package com.smug.school.level.dto;

import com.smug.school.level.Level;
import org.springframework.stereotype.Component;

@Component
public class LevelMapper {

    public LevelResponse toResponse(Level entity) {
        return new LevelResponse(entity.getId(), entity.getName(), entity.getOrderNo());
    }

    public void updateEntity(Level entity, LevelRequest request) {
        entity.setName(request.name().trim());
        entity.setOrderNo(request.orderNo());
    }
}
