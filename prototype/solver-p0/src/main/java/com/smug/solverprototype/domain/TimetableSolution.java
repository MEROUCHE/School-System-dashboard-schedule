package com.smug.solverprototype.domain;

import ai.timefold.solver.core.api.domain.solution.PlanningEntityCollectionProperty;
import ai.timefold.solver.core.api.domain.solution.PlanningScore;
import ai.timefold.solver.core.api.domain.solution.PlanningSolution;
import ai.timefold.solver.core.api.domain.solution.ProblemFactCollectionProperty;
import ai.timefold.solver.core.api.domain.solution.ProblemFactProperty;
import ai.timefold.solver.core.api.domain.valuerange.ValueRangeProvider;
import ai.timefold.solver.core.api.score.HardMediumSoftScore;

import java.util.List;

@PlanningSolution
public class TimetableSolution {

    private String scenario;
    private String note;
    private AcademicYear academicYear;

    @ProblemFactCollectionProperty
    @ValueRangeProvider(id = "roomRange")
    private List<Room> rooms;

    @ProblemFactCollectionProperty
    private List<TimeSlot> timeSlots;

    @ProblemFactCollectionProperty
    private List<Subject> subjects;

    @ProblemFactCollectionProperty
    private List<Teacher> teachers;

    @ProblemFactCollectionProperty
    private List<TeacherUnavailability> teacherUnavailabilities;

    @ProblemFactCollectionProperty
    private List<SchoolClass> classes;

    @ProblemFactCollectionProperty
    private List<TeachingAssignment> teachingAssignments;

    @ProblemFactProperty
    private SolverSettings solverSettings;

    @PlanningEntityCollectionProperty
    private List<Lesson> lessons;

    @PlanningScore
    private HardMediumSoftScore score;

    public TimetableSolution() {
        // Required by Timefold.
    }

    public TimetableSolution(
            String scenario,
            String note,
            AcademicYear academicYear,
            List<Room> rooms,
            List<TimeSlot> timeSlots,
            List<Subject> subjects,
            List<Teacher> teachers,
            List<TeacherUnavailability> teacherUnavailabilities,
            List<SchoolClass> classes,
            List<TeachingAssignment> teachingAssignments,
            SolverSettings solverSettings,
            List<Lesson> lessons
    ) {
        this.scenario = scenario;
        this.note = note;
        this.academicYear = academicYear;
        this.rooms = rooms;
        this.timeSlots = timeSlots;
        this.subjects = subjects;
        this.teachers = teachers;
        this.teacherUnavailabilities = teacherUnavailabilities;
        this.classes = classes;
        this.teachingAssignments = teachingAssignments;
        this.solverSettings = solverSettings;
        this.lessons = lessons;
        this.score = HardMediumSoftScore.ZERO;
    }

    public String getScenario() {
        return scenario;
    }

    public String getNote() {
        return note;
    }

    public AcademicYear getAcademicYear() {
        return academicYear;
    }

    public List<Room> getRooms() {
        return rooms;
    }

    public List<TimeSlot> getTimeSlots() {
        return timeSlots;
    }

    public List<Subject> getSubjects() {
        return subjects;
    }

    public List<Teacher> getTeachers() {
        return teachers;
    }

    public List<TeacherUnavailability> getTeacherUnavailabilities() {
        return teacherUnavailabilities;
    }

    public List<SchoolClass> getClasses() {
        return classes;
    }

    public List<TeachingAssignment> getTeachingAssignments() {
        return teachingAssignments;
    }

    public SolverSettings getSolverSettings() {
        return solverSettings;
    }

    public List<Lesson> getLessons() {
        return lessons;
    }

    public HardMediumSoftScore getScore() {
        return score;
    }

    public void setScore(HardMediumSoftScore score) {
        this.score = score;
    }

    /**
     * Only enabled slots are offered to the solver. The full timeSlots fact
     * collection is kept so later rules can still inspect disabled slots.
     */
    @ValueRangeProvider(id = "timeSlotRange")
    public List<TimeSlot> getEnabledTimeSlots() {
        return timeSlots.stream().filter(TimeSlot::enabled).toList();
    }
}
