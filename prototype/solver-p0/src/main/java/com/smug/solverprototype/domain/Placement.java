package com.smug.solverprototype.domain;

/**
 * One atomic placement value: a time slot and a room. The solver's value range
 * offers only complete pairs on enabled slots; keeping both coordinates in one
 * planning variable means a move assigns or unassigns a lesson in one step, so
 * search never needs to pass through an invalid half-placed state.
 *
 * <p>The record itself permits null components so the independent validator
 * and tests can represent the H-01 inconsistent states that malformed data or
 * manual edits could otherwise introduce.
 */
public record Placement(TimeSlot timeSlot, Room room) {

    public boolean isComplete() {
        return timeSlot != null && room != null;
    }
}
