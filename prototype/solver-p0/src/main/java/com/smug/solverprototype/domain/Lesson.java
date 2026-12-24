package com.smug.solverprototype.domain;

import ai.timefold.solver.core.api.domain.entity.PlanningEntity;
import ai.timefold.solver.core.api.domain.variable.PlanningVariable;

import java.math.BigDecimal;

/**
 * One required lesson occurrence (curriculum weekly hours expanded per class).
 * A lesson is either unplaced (both planning variables null) or placed in one
 * enabled time slot and one room. The Section 7.3 hard and soft rules are
 * intentionally not implemented in P0-1.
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

    @PlanningVariable(valueRangeProviderRefs = "timeSlotRange", allowsUnassigned = true)
    private TimeSlot timeSlot;

    @PlanningVariable(valueRangeProviderRefs = "roomRange", allowsUnassigned = true)
    private Room room;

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

    public TimeSlot getTimeSlot() {
        return timeSlot;
    }

    public void setTimeSlot(TimeSlot timeSlot) {
        this.timeSlot = timeSlot;
    }

    public Room getRoom() {
        return room;
    }

    public void setRoom(Room room) {
        this.room = room;
    }

    public boolean isPlaced() {
        return timeSlot != null && room != null;
    }
}
