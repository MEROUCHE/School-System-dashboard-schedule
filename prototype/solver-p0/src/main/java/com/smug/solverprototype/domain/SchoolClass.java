package com.smug.solverprototype.domain;

public record SchoolClass(
        String id,
        String name,
        String level,
        String stream,
        Room homeRoom,
        Integer capacity
) {
}
