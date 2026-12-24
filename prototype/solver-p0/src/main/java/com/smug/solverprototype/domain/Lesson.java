package com.smug.solverprototype.domain;

import ai.timefold.solver.core.api.domain.entity.PlanningEntity;
import ai.timefold.solver.core.api.domain.entity.PlanningPin;
import ai.timefold.solver.core.api.domain.variable.PlanningVariable;

import java.math.BigDecimal;

/**
 * One required lesson occurrence (curriculum weekly hours expanded per class).
 *
 * <p>A lesson is either unplaced ({@code placement == null}) or has exactly one
 * complete placement (one enabled time slot and one room). Slot and room are
 * kept as one planning variable so every solver move assigns or unassigns both
 * together; the independent hard-rule validator still verifies H-01 directly.
 * A placed lesson may be locked (pinned), in which case the solver must keep
 * its placement.
 */
@PlanningEntity
public class Lesson {

    private String id;
    private SchoolClass schoolClass;
    private Subject subject;
    private Teacher teacher;
    private BigDecimal coefficient;
    private int occurrenceIndex;
    private String requiredRoomType;
    private boolean locked;

    @PlanningVariable(valueRangeProviderRefs = "placementRange", allowsUnassigned = true)
    private Placement placement;

    public Lesson() {
        // Required by Timefold.
    }

    public Lesson(
            String id,
            SchoolClass schoolClass,
            Subject subject,
            Teacher teacher,
            BigDecimal coefficient,
            int occurrenceIndex,
            String requiredRoomType
    ) {
        this.id = id;
        this.schoolClass = schoolClass;
        this.subject = subject;
        this.teacher = teacher;
        this.coefficient = coefficient;
        this.occurrenceIndex = occurrenceIndex;
        this.requiredRoomType = requiredRoomType;
        this.locked = false;
    }

    public String getId() {
        return id;
    }

    public SchoolClass getSchoolClass() {
        return schoolClass;
    }

    public Subject getSubject() {
        return subject;
    }

    public Teacher getTeacher() {
        return teacher;
    }

    public BigDecimal getCoefficient() {
        return coefficient;
    }

    public int getOccurrenceIndex() {
        return occurrenceIndex;
    }

    public String getRequiredRoomType() {
        return requiredRoomType;
    }

    public Room getHomeRoom() {
        return schoolClass.homeRoom();
    }

    public Placement getPlacement() {
        return placement;
    }

    public void setPlacement(Placement placement) {
        this.placement = placement;
    }

    public TimeSlot getTimeSlot() {
        return placement == null ? null : placement.timeSlot();
    }

    public Room getRoom() {
        return placement == null ? null : placement.room();
    }

    public boolean isPlaced() {
        return placement != null && placement.isComplete();
    }

    public boolean isPartiallyPlaced() {
        return placement != null && !placement.isComplete();
    }

    public void placeAt(TimeSlot timeSlot, Room room) {
        if (timeSlot == null || room == null) {
            throw new IllegalArgumentException("A placement requires both a time slot and a room");
        }
        this.placement = new Placement(timeSlot, room);
    }

    public void unplace() {
        this.placement = null;
    }

    @PlanningPin
    public boolean isLocked() {
        return locked;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
    }

    /**
     * Places and locks the lesson. Used for pre-placed locked lessons in the
     * prototype fixtures; invalid locked placements are reported by H-01..H-08.
     */
    public void lockAt(TimeSlot timeSlot, Room room) {
        if (timeSlot == null || room == null) {
            throw new IllegalArgumentException("A locked lesson must be placed in both a time slot and a room");
        }
        placeAt(timeSlot, room);
        this.locked = true;
    }
}
