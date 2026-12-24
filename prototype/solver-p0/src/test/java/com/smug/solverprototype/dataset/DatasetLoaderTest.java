package com.smug.solverprototype.dataset;

import com.smug.solverprototype.domain.Lesson;
import com.smug.solverprototype.domain.Room;
import com.smug.solverprototype.domain.SchoolClass;
import com.smug.solverprototype.domain.SolverSettings;
import com.smug.solverprototype.domain.Teacher;
import com.smug.solverprototype.domain.TeachingAssignment;
import com.smug.solverprototype.domain.TimeSlot;
import com.smug.solverprototype.domain.TimetableSolution;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatasetLoaderTest {

    private static final String DATASET = "/dataset.json";

    @Test
    void loadsTheFictionalTwoClassDatasetWithExactCounts() {
        TimetableSolution solution = DatasetLoader.loadFromClasspath(DATASET);

        assertTrue(solution.getScenario().contains("Fictional"));
        assertTrue(solution.getNote().contains("not official school data"));
        assertEquals("2026-2027", solution.getAcademicYear().label());
        assertEquals(2, solution.getClasses().size());
        assertEquals(4, solution.getSubjects().size());
        assertEquals(4, solution.getTeachers().size());
        assertEquals(4, solution.getRooms().size());
        assertEquals(35, solution.getTimeSlots().size());
        assertEquals(34, solution.getEnabledTimeSlots().size());
        assertEquals(1, solution.getTimeSlots().stream().filter(s -> !s.enabled()).count());
        assertEquals("TS35", solution.getTimeSlots().stream().filter(s -> !s.enabled()).findFirst().orElseThrow().id());
        assertEquals(8, solution.getTeachingAssignments().size());
        assertEquals(2, solution.getTeacherUnavailabilities().size());
        assertEquals(20, solution.getLessons().size());
        assertEquals("C1", lessonOf(solution, "C1-MATH-1").getSchoolClass().id());
        assertEquals("C2", lessonOf(solution, "C2-ANG-2").getSchoolClass().id());
        assertNull(lessonOf(solution, "C1-MATH-1").getTimeSlot());
        assertNull(lessonOf(solution, "C1-MATH-1").getRoom());
        assertFalse(lessonOf(solution, "C1-MATH-1").isPlaced());
        assertTrue(solution.getTeachers().stream().allMatch(teacher -> teacher.weeklyMaxHours() == null));
    }

    @Test
    void expandsCurriculumHoursIntoLessonOccurrencesPerClass() {
        TimetableSolution solution = DatasetLoader.loadFromClasspath(DATASET);

        Map<String, Long> perClass = solution.getLessons().stream()
                .collect(Collectors.groupingBy(l -> l.getSchoolClass().id(), Collectors.counting()));
        assertEquals(Map.of("C1", 10L, "C2", 10L), perClass);
        assertEquals(20, solution.getLessons().stream().map(Lesson::getId).distinct().count());

        Map<String, Long> expectedHours = Map.of("MATH", 4L, "PHY", 2L, "TECH", 2L, "ANG", 2L);
        for (String classId : List.of("C1", "C2")) {
            Map<String, Long> hoursBySubject = solution.getLessons().stream()
                    .filter(l -> l.getSchoolClass().id().equals(classId))
                    .collect(Collectors.groupingBy(l -> l.getSubject().code(), Collectors.counting()));
            assertEquals(expectedHours, hoursBySubject);
        }

        Lesson math = lessonOf(solution, "C1-MATH-4");
        assertEquals(4, math.getOccurrenceIndex());
        assertEquals("T1", math.getTeacher().id());
        assertEquals(0, new BigDecimal("3.0").compareTo(math.getCoefficient()));
        assertNull(math.getRequiredRoomType());
        assertEquals("R1", math.getHomeRoom().id());

        Lesson physics = lessonOf(solution, "C2-PHY-2");
        assertEquals("T2", physics.getTeacher().id());
        assertEquals("lab", physics.getRequiredRoomType());
        assertEquals("R3", physics.getHomeRoom().id());

        Lesson technology = lessonOf(solution, "C1-TECH-1");
        assertEquals("T3", technology.getTeacher().id());
        assertEquals("computer_room", technology.getRequiredRoomType());
    }

    @Test
    void classesShareTeachersAndTheSingleLabSoClashesCanOccur() {
        TimetableSolution solution = DatasetLoader.loadFromClasspath(DATASET);

        Map<String, Set<String>> classesByTeacher = solution.getTeachingAssignments().stream()
                .collect(Collectors.groupingBy(
                        a -> a.teacher().id(),
                        Collectors.mapping(a -> a.schoolClass().id(), Collectors.toSet())));
        assertEquals(4, classesByTeacher.size());
        assertTrue(classesByTeacher.values().stream().allMatch(classes -> classes.equals(Set.of("C1", "C2"))));

        List<Room> labs = solution.getRooms().stream().filter(r -> r.roomType().equals("lab")).toList();
        assertEquals(1, labs.size());
        assertEquals("R2", labs.get(0).id());
        for (SchoolClass schoolClass : solution.getClasses()) {
            boolean needsLab = solution.getLessons().stream()
                    .filter(l -> l.getSchoolClass().id().equals(schoolClass.id()))
                    .anyMatch(l -> "lab".equals(l.getRequiredRoomType()));
            assertTrue(needsLab, schoolClass.id() + " must require the shared lab");
        }

        Map<String, List<TeachingAssignment>> assignmentsByClassSubject = solution.getTeachingAssignments().stream()
                .collect(Collectors.groupingBy(a -> a.schoolClass().id() + "/" + a.subject().code()));
        assertEquals(8, assignmentsByClassSubject.size());
        assertTrue(assignmentsByClassSubject.values().stream().allMatch(list -> list.size() == 1));
    }

    @Test
    void solverSettingsArePositiveFictionalPlaceholders() {
        TimetableSolution solution = DatasetLoader.loadFromClasspath(DATASET);
        SolverSettings settings = solution.getSolverSettings();

        assertEquals(10, settings.classGapWeight());
        assertEquals(6, settings.teacherGapWeight());
        assertEquals(4, settings.heavySubjectWeight());
        assertEquals(3, settings.subjectSpreadWeight());
        assertEquals(16, settings.weeklyHoursLimit());
        assertEquals(SolverSettings.DEFAULT_WEEKLY_HOURS_LIMIT, settings.weeklyHoursLimit());
        assertEquals(120, settings.solveTimeLimitSeconds());
        assertEquals(0, new BigDecimal("2.5").compareTo(settings.heavySubjectCoefficientThreshold()));
        assertTrue(settings.isHeavy(new BigDecimal("3.0")));
        assertFalse(settings.isHeavy(new BigDecimal("2.5")));
        assertFalse(settings.isHeavy(new BigDecimal("2.0")));
    }

    @Test
    void omittingWeeklyHoursLimitUsesTheDefault16() {
        TimetableSolution solution = DatasetLoader.parseJson(fromDataset(
                "\"weeklyHoursLimit\": 16,\n",
                ""));

        assertEquals(16, solution.getSolverSettings().weeklyHoursLimit());
    }

    @Test
    void parsesPerTeacherWeeklyOvertimeOverride() {
        TimetableSolution solution = DatasetLoader.parseJson(fromDataset(
                "\"subjectCode\": \"MATH\", \"dailyMaxHours\": 4, \"weeklyMaxHours\": null",
                "\"subjectCode\": \"MATH\", \"dailyMaxHours\": 4, \"weeklyMaxHours\": 20"));

        Teacher mathTeacher = solution.getTeachers().stream()
                .filter(teacher -> teacher.id().equals("T1"))
                .findFirst()
                .orElseThrow();
        assertEquals(20, mathTeacher.weeklyMaxHours());
        assertEquals(20, solution.getSolverSettings().effectiveWeeklyLimit(mathTeacher));
        assertTrue(solution.getTeachers().stream()
                .filter(teacher -> !teacher.id().equals("T1"))
                .allMatch(teacher -> teacher.weeklyMaxHours() == null));
    }

    @Test
    void enabledTimeSlotRangeExcludesDisabledSlots() {
        TimetableSolution solution = DatasetLoader.loadFromClasspath(DATASET);

        List<TimeSlot> enabled = solution.getEnabledTimeSlots();
        assertEquals(34, enabled.size());
        assertTrue(enabled.stream().allMatch(TimeSlot::enabled));
        assertTrue(enabled.stream().noneMatch(slot -> slot.id().equals("TS35")));
        assertEquals(35, solution.getTimeSlots().size());
    }

    @Test
    void rejectsUnknownHomeRoom() {
        assertInvalid(fromDataset("\"homeRoomId\": \"R1\"", "\"homeRoomId\": \"R99\""),
                "unknown home room R99");
    }

    @Test
    void rejectsUnknownTeacherInUnavailability() {
        assertInvalid(fromDataset(
                        "{\"teacherId\": \"T1\", \"timeSlotId\": \"TS8\"}",
                        "{\"teacherId\": \"T99\", \"timeSlotId\": \"TS8\"}"),
                "unknown teacher T99");
    }

    @Test
    void rejectsUnknownTimeSlotInUnavailability() {
        assertInvalid(fromDataset(
                        "{\"teacherId\": \"T1\", \"timeSlotId\": \"TS8\"}",
                        "{\"teacherId\": \"T1\", \"timeSlotId\": \"TS999\"}"),
                "unknown time slot TS999");
    }

    @Test
    void rejectsDuplicateTeacherUnavailability() {
        assertInvalid(fromDataset(
                        "\"timeSlotId\": \"TS15\"",
                        "\"timeSlotId\": \"TS8\""),
                "Duplicate unavailability for teacher T1 slot TS8");
    }

    @Test
    void rejectsMissingTeachingAssignment() {
        assertInvalid(fromDataset(
                        "    {\"classId\": \"C2\", \"subjectCode\": \"MATH\", \"teacherId\": \"T1\"},\n",
                        ""),
                "Missing teaching assignment for class C2 subject MATH");
    }

    @Test
    void rejectsTeacherAssignedOutsideSpecialty() {
        assertInvalid(fromDataset(
                        "{\"classId\": \"C2\", \"subjectCode\": \"PHY\", \"teacherId\": \"T2\"}",
                        "{\"classId\": \"C2\", \"subjectCode\": \"PHY\", \"teacherId\": \"T1\"}"),
                "not specialised in PHY");
    }

    @Test
    void rejectsRoomTypeWithNoMatchingRoom() {
        assertInvalid(fromDataset(
                        "\"requiredRoomType\": \"lab\"",
                        "\"requiredRoomType\": \"art_room\""),
                "has no matching room");
    }

    @Test
    void rejectsDuplicateTeacherEmail() {
        assertInvalid(fromDataset(
                        "\"email\": \"t2@example.test\"",
                        "\"email\": \"t1@example.test\""),
                "Duplicate teacher email");
    }

    @Test
    void rejectsSolveTimeLimitAboveThe120SecondPrototypeBudget() {
        assertInvalid(fromDataset(
                        "\"solveTimeLimitSeconds\": 120",
                        "\"solveTimeLimitSeconds\": 121"),
                "between 1 and 120");
    }

    @Test
    void rejectsNonPositiveSoftWeight() {
        assertInvalid(fromDataset(
                        "\"subjectSpreadWeight\": 3",
                        "\"subjectSpreadWeight\": 0"),
                "weights must be positive");
    }

    @Test
    void rejectsOutOfRangeWeeklyHoursLimit() {
        assertInvalid(fromDataset(
                        "\"weeklyHoursLimit\": 16",
                        "\"weeklyHoursLimit\": 0"),
                "weeklyHoursLimit must be between 1 and 35");
        assertInvalid(fromDataset(
                        "\"weeklyHoursLimit\": 16",
                        "\"weeklyHoursLimit\": 36"),
                "weeklyHoursLimit must be between 1 and 35");
    }

    @Test
    void rejectsOutOfRangeTeacherWeeklyOverride() {
        assertInvalid(fromDataset(
                        "\"subjectCode\": \"MATH\", \"dailyMaxHours\": 4, \"weeklyMaxHours\": null",
                        "\"subjectCode\": \"MATH\", \"dailyMaxHours\": 4, \"weeklyMaxHours\": 0"),
                "weeklyMaxHours must be between 1 and 35 or null");
        assertInvalid(fromDataset(
                        "\"subjectCode\": \"MATH\", \"dailyMaxHours\": 4, \"weeklyMaxHours\": null",
                        "\"subjectCode\": \"MATH\", \"dailyMaxHours\": 4, \"weeklyMaxHours\": 36"),
                "weeklyMaxHours must be between 1 and 35 or null");
    }

    @Test
    void rejectsMalformedJson() {
        DatasetException error = assertThrows(DatasetException.class,
                () -> DatasetLoader.parseJson("{\"scenario\": "));
        assertTrue(error.getMessage().contains("Invalid dataset JSON"));
    }

    private static Lesson lessonOf(TimetableSolution solution, String lessonId) {
        return solution.getLessons().stream()
                .filter(l -> l.getId().equals(lessonId))
                .findFirst()
                .orElseThrow();
    }

    private static void assertInvalid(String json, String expectedMessagePart) {
        DatasetException error = assertThrows(DatasetException.class, () -> DatasetLoader.parseJson(json));
        assertNotNull(error.getMessage());
        assertTrue(error.getMessage().contains(expectedMessagePart),
                "Expected message containing '" + expectedMessagePart + "' but was: " + error.getMessage());
    }

    private static String fromDataset(String search, String replacement) {
        String json = defaultDatasetJson();
        assertTrue(json.contains(search), "Dataset JSON does not contain fixture text: " + search);
        return json.replace(search, replacement);
    }

    private static String defaultDatasetJson() {
        try (InputStream in = DatasetLoaderTest.class.getResourceAsStream(DATASET)) {
            assertNotNull(in, "Dataset resource missing");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8)
                    .replace("\r\n", "\n")
                    .replace('\r', '\n');
        } catch (IOException e) {
            throw new IllegalStateException("Could not read " + DATASET, e);
        }
    }
}
