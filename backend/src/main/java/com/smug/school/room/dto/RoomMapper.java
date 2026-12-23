package com.smug.school.room.dto;

import com.smug.school.room.Room;
import org.springframework.stereotype.Component;

@Component
public class RoomMapper {

    public RoomResponse toResponse(Room entity) {
        return new RoomResponse(entity.getId(), entity.getName(), entity.getCapacity(), entity.getRoomType());
    }

    public void updateEntity(Room entity, RoomRequest request) {
        entity.setName(request.name().trim());
        entity.setCapacity(request.capacity());
        entity.setRoomType(request.roomType().trim());
    }
}
