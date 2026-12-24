package com.smug.solverprototype.dataset;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smug.solverprototype.domain.AcademicYear;
import com.smug.solverprototype.domain.Lesson;
import com.smug.solverprototype.domain.Room;
import com.smug.solverprototype.domain.SchoolClass;
import com.smug.solverprototype.domain.SolverSettings;
import com.smug.solverprototype.domain.Subject;
import com.smug.solverprototype.domain.Teacher;
import com.smug.solverprototype.domain.TeacherUnavailability;
import com.smug.solverprototype.domain.TeachingAssignment;
import com.smug.solverprototype.domain.TimeSlot;
import com.smug.solverprototype.domain.TimetableSolution;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Loads the fictional P0-1 JSON dataset and expands curriculum entries and
 * active teaching assignments into lesson occurrences. It validates dataset
 * integrity and references only; it does not enforce Section 7.3 solver rules.
 */
public final class DatasetLoader {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private DatasetLoader() {
    }

    public static TimetableSolution loadFromClasspath(String resourcePath) {
        try (InputStream in = DatasetLoader.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                throw new DatasetException("Dataset resource not found on classpath: " + resourcePath);
            }
            return parse(MAPPER.readValue(in, DatasetDto.class));
        } catch (JsonProcessingException e) {
            throw new DatasetException("Invalid dataset JSON in " + resourcePath + ": " + e.getOriginalMessage(), e);
        } catch (IOException e) {
            throw new DatasetException("Could not read dataset resource " + resourcePath, e);
        }
    }

    public static TimetableSolution load(Path datasetPath) {
        try (InputStream in = Files.newInputStream(datasetPath)) {
            return parse(MAPPER.readValue(in, DatasetDto.class));
        } catch (JsonProcessingException e) {
            throw new DatasetException("Invalid dataset JSON in " + datasetPath + ": " + e.getOriginalMessage(), e);
        } catch (IOException e) {
            throw new DatasetException("Could not read dataset file " + datasetPath, e);
        }
    }

    public static TimetableSolution parseJson(String json) {
        try {
            return parse(MAPPER.readValue(json, DatasetDto.class));
        } catch (JsonProcessingException e) {
            throw new DatasetException("Invalid dataset JSON: " + e.getOriginalMessage(), e);
        }
    }

    private static TimetableSolution parse(DatasetDto dto) {
        if (dto == null) {
            throw new DatasetException("Dataset is empty");
        }
        String scenario = requireText(dto.scenario(), "scenario");
        String note = dto.note() == null ? "" : dto.note();

        AcademicYear academicYear = parseAcademicYear(dto.academicYear());
        SolverSettings settings = parseSettings(dto.solverSettings());

        List<Room> rooms = mapRooms(dto.rooms());
        Map<String, Room> roomsById = index(rooms, Room::id, "room");
        List<TimeSlot> timeSlots = mapTimeSlots(dto.timeSlots());
        Map<String, TimeSlot> timeSlotsById = index(timeSlots, TimeSlot::id, "time slot");
        List<Subject> subjects = mapSubjects(dto.subjects());
        Map<String, Subject> subjectsById = index(subjects, Subject::id, "subject");
        Map<String, Subject> subjectsByCode = index(subjects, Subject::code, "subject code");
        List<Teacher> teachers = mapTeachers(dto.teachers(), subjectsByCode);
        Map<String, Teacher> teachersById = index(teachers, Teacher::id, "teacher");
        List<SchoolClass> classes = mapClasses(dto.classes(), roomsById);
        Map<String, SchoolClass> classesById = index(classes, SchoolClass::id, "class");
        List<TeacherUnavailability> unavailabilities =
                mapUnavailabilities(dto.teacherUnavailabilities(), teachersById, timeSlotsById);
        List<CurriculumEntryDto> curriculum = validateCurriculum(
                dto.curriculum(), subjectsByCode, rooms
        );
        List<TeachingAssignment> assignments = mapAssignments(
                dto.teachingAssignments(), classesById, subjectsByCode, teachersById
        );
        Map<String, TeachingAssignment> assignmentsByClassSubject = new HashMap<>();
        for (TeachingAssignment assignment : assignments) {
            assignmentsByClassSubject.put(
                    key(assignment.schoolClass().id(), assignment.subject().code()),
                    assignment
            );
        }

        List<Lesson> lessons = generateLessons(classes, curriculum, assignmentsByClassSubject, subjectsByCode);
        if (lessons.isEmpty()) {
            throw new DatasetException("Dataset produced no lesson occurrences");
        }

        return new TimetableSolution(
                scenario,
                note,
                academicYear,
                new ArrayList<>(rooms),
                new ArrayList<>(timeSlots),
                new ArrayList<>(subjects),
                new ArrayList<>(teachers),
                new ArrayList<>(unavailabilities),
                new ArrayList<>(classes),
                new ArrayList<>(assignments),
                settings,
                new ArrayList<>(lessons)
        );
    }

    private static AcademicYear parseAcademicYear(AcademicYearDto dto) {
        if (dto == null) {
            throw new DatasetException("academicYear is required");
        }
        String label = requireText(dto.label(), "academicYear.label");
        LocalDate start = parseDate(dto.startDate(), "academicYear.startDate");
        LocalDate end = parseDate(dto.endDate(), "academicYear.endDate");
        if (!end.isAfter(start)) {
            throw new DatasetException("academicYear.endDate must be after startDate");
        }
        return new AcademicYear(label, start, end);
    }

    private static SolverSettings parseSettings(SolverSettingsDto dto) {
        if (dto == null) {
            throw new DatasetException("solverSettings is required");
        }
        if (dto.classGapWeight() <= 0 || dto.teacherGapWeight() <= 0
                || dto.heavySubjectWeight() <= 0 || dto.subjectSpreadWeight() <= 0) {
            throw new DatasetException("solverSettings weights must be positive");
        }
        int weeklyHoursLimit = dto.weeklyHoursLimit() == null
                ? SolverSettings.DEFAULT_WEEKLY_HOURS_LIMIT
                : dto.weeklyHoursLimit();
        if (weeklyHoursLimit < 1 || weeklyHoursLimit > 35) {
            throw new DatasetException("solverSettings.weeklyHoursLimit must be between 1 and 35");
        }
        if (dto.heavySubjectCoefficientThreshold() == null
                || dto.heavySubjectCoefficientThreshold().signum() <= 0) {
            throw new DatasetException("solverSettings.heavySubjectCoefficientThreshold must be positive");
        }
        if (dto.solveTimeLimitSeconds() < 1 || dto.solveTimeLimitSeconds() > 120) {
            throw new DatasetException("solverSettings.solveTimeLimitSeconds must be between 1 and 120");
        }
        return new SolverSettings(
                dto.classGapWeight(),
                dto.teacherGapWeight(),
                dto.heavySubjectWeight(),
                dto.subjectSpreadWeight(),
                weeklyHoursLimit,
                dto.heavySubjectCoefficientThreshold(),
                dto.solveTimeLimitSeconds()
        );
    }

    private static List<Room> mapRooms(List<RoomDto> dtos) {
        List<RoomDto> list = requireList(dtos, "rooms");
        List<Room> rooms = new ArrayList<>();
        for (RoomDto dto : list) {
            String id = requireText(dto.id(), "room.id");
            String name = requireText(dto.name(), "room.name");
            if (dto.capacity() <= 0) {
                throw new DatasetException("Room " + id + " capacity must be positive");
            }
            String type = requireText(dto.roomType(), "room.roomType");
            rooms.add(new Room(id, name, dto.capacity(), type));
        }
        return rooms;
    }

    private static List<TimeSlot> mapTimeSlots(List<TimeSlotDto> dtos) {
        List<TimeSlotDto> list = requireList(dtos, "timeSlots");
        List<TimeSlot> slots = new ArrayList<>();
        Set<String> dayPeriodKeys = new HashSet<>();
        for (TimeSlotDto dto : list) {
            String id = requireText(dto.id(), "timeSlot.id");
            if (dto.dayNo() < 1 || dto.dayNo() > 5) {
                throw new DatasetException("Time slot " + id + " dayNo must be between 1 and 5");
            }
            if (dto.periodNo() < 1 || dto.periodNo() > 7) {
                throw new DatasetException("Time slot " + id + " periodNo must be between 1 and 7");
            }
            String start = requireText(dto.startTime(), "timeSlot.startTime");
            String end = requireText(dto.endTime(), "timeSlot.endTime");
            if (!dayPeriodKeys.add(key(String.valueOf(dto.dayNo()), String.valueOf(dto.periodNo())))) {
                throw new DatasetException("Duplicate time slot day/period: day " + dto.dayNo()
                        + " period " + dto.periodNo());
            }
            slots.add(new TimeSlot(id, dto.dayNo(), dto.periodNo(), start, end, dto.enabled()));
        }
        if (slots.stream().noneMatch(TimeSlot::enabled)) {
            throw new DatasetException("Dataset must contain at least one enabled time slot");
        }
        return slots;
    }

    private static List<Subject> mapSubjects(List<SubjectDto> dtos) {
        List<SubjectDto> list = requireList(dtos, "subjects");
        List<Subject> subjects = new ArrayList<>();
        for (SubjectDto dto : list) {
            subjects.add(new Subject(
                    requireText(dto.id(), "subject.id"),
                    requireText(dto.code(), "subject.code"),
                    requireText(dto.name(), "subject.name")
            ));
        }
        return subjects;
    }

    private static List<Teacher> mapTeachers(List<TeacherDto> dtos, Map<String, Subject> subjectsByCode) {
        List<TeacherDto> list = requireList(dtos, "teachers");
        List<Teacher> teachers = new ArrayList<>();
        Set<String> emails = new HashSet<>();
        for (TeacherDto dto : list) {
            String id = requireText(dto.id(), "teacher.id");
            String name = requireText(dto.name(), "teacher.name");
            String email = requireText(dto.email(), "teacher.email");
            if (!emails.add(email)) {
                throw new DatasetException("Duplicate teacher email: " + email);
            }
            String subjectCode = requireText(dto.subjectCode(), "teacher.subjectCode");
            if (!subjectsByCode.containsKey(subjectCode)) {
                throw new DatasetException("Teacher " + id + " references unknown subject code " + subjectCode);
            }
            Integer dailyMax = dto.dailyMaxHours();
            if (dailyMax != null && (dailyMax < 1 || dailyMax > 7)) {
                throw new DatasetException("Teacher " + id + " dailyMaxHours must be between 1 and 7 or null");
            }
            Integer weeklyMax = dto.weeklyMaxHours();
            if (weeklyMax != null && (weeklyMax < 1 || weeklyMax > 35)) {
                throw new DatasetException("Teacher " + id + " weeklyMaxHours must be between 1 and 35 or null");
            }
            teachers.add(new Teacher(id, name, email, subjectCode, dailyMax, weeklyMax));
        }
        return teachers;
    }

    private static List<SchoolClass> mapClasses(List<SchoolClassDto> dtos, Map<String, Room> roomsById) {
        List<SchoolClassDto> list = requireList(dtos, "classes");
        List<SchoolClass> classes = new ArrayList<>();
        for (SchoolClassDto dto : list) {
            String id = requireText(dto.id(), "class.id");
            String name = requireText(dto.name(), "class.name");
            String level = requireText(dto.level(), "class.level");
            String stream = requireText(dto.stream(), "class.stream");
            String homeRoomId = requireText(dto.homeRoomId(), "class.homeRoomId");
            Room homeRoom = roomsById.get(homeRoomId);
            if (homeRoom == null) {
                throw new DatasetException("Class " + id + " references unknown home room " + homeRoomId);
            }
            Integer capacity = dto.capacity();
            if (capacity != null && capacity <= 0) {
                throw new DatasetException("Class " + id + " capacity must be positive or null");
            }
            classes.add(new SchoolClass(id, name, level, stream, homeRoom, capacity));
        }
        return classes;
    }

    private static List<TeacherUnavailability> mapUnavailabilities(
            List<TeacherUnavailabilityDto> dtos,
            Map<String, Teacher> teachersById,
            Map<String, TimeSlot> timeSlotsById
    ) {
        List<TeacherUnavailabilityDto> list = dtos == null ? List.of() : dtos;
        List<TeacherUnavailability> result = new ArrayList<>();
        Set<String> pairs = new HashSet<>();
        for (TeacherUnavailabilityDto dto : list) {
            String teacherId = requireText(dto.teacherId(), "teacherUnavailability.teacherId");
            String timeSlotId = requireText(dto.timeSlotId(), "teacherUnavailability.timeSlotId");
            Teacher teacher = teachersById.get(teacherId);
            if (teacher == null) {
                throw new DatasetException("Unavailability references unknown teacher " + teacherId);
            }
            TimeSlot slot = timeSlotsById.get(timeSlotId);
            if (slot == null) {
                throw new DatasetException("Unavailability references unknown time slot " + timeSlotId);
            }
            if (!pairs.add(key(teacherId, timeSlotId))) {
                throw new DatasetException("Duplicate unavailability for teacher " + teacherId + " slot " + timeSlotId);
            }
            result.add(new TeacherUnavailability(teacher, slot));
        }
        return result;
    }

    private static List<CurriculumEntryDto> validateCurriculum(
            List<CurriculumEntryDto> dtos,
            Map<String, Subject> subjectsByCode,
            List<Room> rooms
    ) {
        List<CurriculumEntryDto> list = requireList(dtos, "curriculum");
        Set<String> keys = new HashSet<>();
        Set<String> roomTypes = new HashSet<>();
        for (Room room : rooms) {
            roomTypes.add(room.roomType());
        }
        for (CurriculumEntryDto dto : list) {
            String level = requireText(dto.level(), "curriculum.level");
            String stream = requireText(dto.stream(), "curriculum.stream");
            String subjectCode = requireText(dto.subjectCode(), "curriculum.subjectCode");
            if (!subjectsByCode.containsKey(subjectCode)) {
                throw new DatasetException("Curriculum references unknown subject code " + subjectCode);
            }
            if (dto.coefficient() == null || dto.coefficient().signum() <= 0) {
                throw new DatasetException("Curriculum coefficient must be positive for " + level + "/" + stream + "/" + subjectCode);
            }
            if (dto.weeklyHours() <= 0) {
                throw new DatasetException("Curriculum weeklyHours must be positive for " + level + "/" + stream + "/" + subjectCode);
            }
            String requiredRoomType = dto.requiredRoomType();
            if (requiredRoomType != null) {
                requireText(requiredRoomType, "curriculum.requiredRoomType");
                if (!roomTypes.contains(requiredRoomType)) {
                    throw new DatasetException("Curriculum requiredRoomType '" + requiredRoomType
                            + "' has no matching room");
                }
            }
            if (!keys.add(key(key(level, stream), subjectCode))) {
                throw new DatasetException("Duplicate curriculum entry for " + level + "/" + stream + "/" + subjectCode);
            }
        }
        return list;
    }

    private static List<TeachingAssignment> mapAssignments(
            List<TeachingAssignmentDto> dtos,
            Map<String, SchoolClass> classesById,
            Map<String, Subject> subjectsByCode,
            Map<String, Teacher> teachersById
    ) {
        List<TeachingAssignmentDto> list = requireList(dtos, "teachingAssignments");
        List<TeachingAssignment> result = new ArrayList<>();
        Set<String> pairs = new HashSet<>();
        for (TeachingAssignmentDto dto : list) {
            String classId = requireText(dto.classId(), "teachingAssignment.classId");
            String subjectCode = requireText(dto.subjectCode(), "teachingAssignment.subjectCode");
            String teacherId = requireText(dto.teacherId(), "teachingAssignment.teacherId");
            SchoolClass schoolClass = classesById.get(classId);
            if (schoolClass == null) {
                throw new DatasetException("Teaching assignment references unknown class " + classId);
            }
            Subject subject = subjectsByCode.get(subjectCode);
            if (subject == null) {
                throw new DatasetException("Teaching assignment references unknown subject " + subjectCode);
            }
            Teacher teacher = teachersById.get(teacherId);
            if (teacher == null) {
                throw new DatasetException("Teaching assignment references unknown teacher " + teacherId);
            }
            if (!teacher.subjectCode().equals(subjectCode)) {
                throw new DatasetException("Teacher " + teacherId + " is not specialised in " + subjectCode);
            }
            if (!pairs.add(key(classId, subjectCode))) {
                throw new DatasetException("Duplicate teaching assignment for class " + classId + " subject " + subjectCode);
            }
            result.add(new TeachingAssignment(schoolClass, subject, teacher));
        }
        return result;
    }

    private static List<Lesson> generateLessons(
            List<SchoolClass> classes,
            List<CurriculumEntryDto> curriculum,
            Map<String, TeachingAssignment> assignments,
            Map<String, Subject> subjectsByCode
    ) {
        List<Lesson> lessons = new ArrayList<>();
        Set<String> lessonIds = new HashSet<>();
        for (SchoolClass schoolClass : classes) {
            List<CurriculumEntryDto> matching = curriculum.stream()
                    .filter(c -> c.level().equals(schoolClass.level()) && c.stream().equals(schoolClass.stream()))
                    .toList();
            if (matching.isEmpty()) {
                throw new DatasetException("No curriculum entries for class " + schoolClass.id()
                        + " (" + schoolClass.level() + "/" + schoolClass.stream() + ")");
            }
            for (CurriculumEntryDto entry : matching) {
                TeachingAssignment assignment = assignments.get(key(schoolClass.id(), entry.subjectCode()));
                if (assignment == null) {
                    throw new DatasetException("Missing teaching assignment for class " + schoolClass.id()
                            + " subject " + entry.subjectCode());
                }
                Subject subject = subjectsByCode.get(entry.subjectCode());
                for (int i = 1; i <= entry.weeklyHours(); i++) {
                    String lessonId = schoolClass.id() + "-" + subject.code() + "-" + i;
                    if (!lessonIds.add(lessonId)) {
                        throw new DatasetException("Duplicate lesson id generated: " + lessonId);
                    }
                    lessons.add(new Lesson(
                            lessonId,
                            schoolClass,
                            subject,
                            assignment.teacher(),
                            entry.coefficient(),
                            i,
                            entry.requiredRoomType()
                    ));
                }
            }
        }
        return lessons;
    }

    private static LocalDate parseDate(String value, String field) {
        String text = requireText(value, field);
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new DatasetException(field + " is not an ISO date: " + text);
        }
    }

    private static String key(String left, String right) {
        return left + "\u0000" + right;
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new DatasetException(field + " is required");
        }
        return value.trim();
    }

    private static <T> List<T> requireList(List<T> list, String field) {
        if (list == null) {
            throw new DatasetException(field + " is required");
        }
        if (list.isEmpty()) {
            throw new DatasetException(field + " must not be empty");
        }
        return list;
    }

    private static <T> Map<String, T> index(List<T> items, Function<T, String> idFn, String kind) {
        Map<String, T> byId = new LinkedHashMap<>();
        for (T item : items) {
            String id = idFn.apply(item);
            if (byId.putIfAbsent(id, item) != null) {
                throw new DatasetException("Duplicate " + kind + ": " + id);
            }
        }
        return byId;
    }

    public record AcademicYearDto(String label, String startDate, String endDate) {
    }

    public record SolverSettingsDto(
            long classGapWeight,
            long teacherGapWeight,
            long heavySubjectWeight,
            long subjectSpreadWeight,
            Integer weeklyHoursLimit,
            BigDecimal heavySubjectCoefficientThreshold,
            int solveTimeLimitSeconds
    ) {
    }

    public record RoomDto(String id, String name, int capacity, String roomType) {
    }

    public record TimeSlotDto(
            String id,
            int dayNo,
            int periodNo,
            String startTime,
            String endTime,
            boolean enabled
    ) {
    }

    public record SubjectDto(String id, String code, String name) {
    }

    public record TeacherDto(
            String id,
            String name,
            String email,
            String subjectCode,
            Integer dailyMaxHours,
            Integer weeklyMaxHours
    ) {
    }

    public record TeacherUnavailabilityDto(String teacherId, String timeSlotId) {
    }

    public record SchoolClassDto(
            String id,
            String name,
            String level,
            String stream,
            String homeRoomId,
            Integer capacity
    ) {
    }

    public record CurriculumEntryDto(
            String level,
            String stream,
            String subjectCode,
            BigDecimal coefficient,
            int weeklyHours,
            String requiredRoomType
    ) {
    }

    public record TeachingAssignmentDto(String classId, String subjectCode, String teacherId) {
    }

    public record DatasetDto(
            String scenario,
            String note,
            AcademicYearDto academicYear,
            SolverSettingsDto solverSettings,
            List<RoomDto> rooms,
            List<TimeSlotDto> timeSlots,
            List<SubjectDto> subjects,
            List<TeacherDto> teachers,
            List<TeacherUnavailabilityDto> teacherUnavailabilities,
            List<SchoolClassDto> classes,
            List<CurriculumEntryDto> curriculum,
            List<TeachingAssignmentDto> teachingAssignments
    ) {
    }
}
