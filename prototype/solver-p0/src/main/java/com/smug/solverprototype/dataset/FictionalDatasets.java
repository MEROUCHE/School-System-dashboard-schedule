package com.smug.solverprototype.dataset;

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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Deterministic, explicitly fictional P0-2 scenario builders. They build
 * in-memory TimetableSolution objects directly so the 4-class and 20-class
 * heavy-load scenarios and the deliberately impossible scenario stay compact
 * and reproducible in tests and benchmarks.
 *
 * <p>Every name, date, coefficient, weekly hour, weight, threshold and limit
 * here is a fictional experiment placeholder, not official school data,
 * recommended defaults or a school rule.
 */
public final class FictionalDatasets {

    public static final String TWO_CLASS = "two-class";
    public static final String FOUR_CLASS = "four-class";
    public static final String TWENTY_CLASS = "twenty-class";
    public static final String IMPOSSIBLE_DAILY_LIMIT = "impossible-daily-limit";

    private static final AcademicYear ACADEMIC_YEAR = new AcademicYear(
            "2026-2027", LocalDate.parse("2026-09-06"), LocalDate.parse("2027-06-30"));

    private static final BigDecimal HEAVY_THRESHOLD = new BigDecimal("2.5");

    private FictionalDatasets() {
    }

    public static TimetableSolution byName(String scenarioName) {
        return switch (scenarioName) {
            case TWO_CLASS -> DatasetLoader.loadFromClasspath("/dataset.json");
            case FOUR_CLASS -> fourClass();
            case TWENTY_CLASS -> twentyClass();
            case IMPOSSIBLE_DAILY_LIMIT -> impossibleDailyLimit();
            default -> throw new IllegalArgumentException(
                    "Unknown scenario '" + scenarioName + "'. Use one of: "
                            + TWO_CLASS + ", " + FOUR_CLASS + ", " + TWENTY_CLASS + ", " + IMPOSSIBLE_DAILY_LIMIT);
        };
    }

    /**
     * 4 classes, 28 periods per class (112 lessons: Sport is 2 periods/week and
     * no other subject is padded), 11 shared teachers, 1 shared lab and
     * 1 shared computer room, 2 unavailable slots per teacher. Every teacher's
     * assigned load is at most the default 16-period weekly hard limit.
     */
    public static TimetableSolution fourClass() {
        List<SubjectSpec> subjects = List.of(
                new SubjectSpec("MATH", "Mathematics", "4.0", 6, null, 2, 4),
                new SubjectSpec("PHY", "Physics", "3.0", 4, "lab", 2, 4),
                new SubjectSpec("TECH", "Technology", "2.5", 4, "computer_room", 2, 4),
                new SubjectSpec("ANG", "English", "2.0", 4, null, 1, 5),
                new SubjectSpec("HIST", "History", "1.5", 4, null, 1, 5),
                new SubjectSpec("ARTS", "Arts", "1.5", 4, null, 2, 4),
                new SubjectSpec("SPORT", "Sport", "1.0", 2, null, 1, 5)
        );
        return build(
                "Fictional P0-2 heavy-load 4-class scenario (28 periods per class, Sport 2h)",
                "Fictional experiment data only; not official school data or rules. 4 classes x 28 hours (Sport 2h, no padding), 11 shared teachers within the 16-period weekly hard limit, 1 shared lab, 1 shared computer room, teacher unavailability.",
                subjects,
                4,
                1,
                1,
                2,
                new SolverSettings(10, 6, 4, 3, SolverSettings.DEFAULT_WEEKLY_HOURS_LIMIT, HEAVY_THRESHOLD, 120)
        );
    }

    /**
     * 20 classes, 28 periods per class (560 lessons: Sport is 2 periods/week
     * and no other subject is padded), 38 shared teachers staffed so no
     * subject is short under the default 16-period weekly hard limit,
     * 3 shared labs and 3 shared computer rooms, 2 unavailable slots per teacher.
     */
    public static TimetableSolution twentyClass() {
        List<SubjectSpec> subjects = List.of(
                // 20 classes x 6h = 120h; at 16h/week a teacher can cover 2 MATH classes -> 10 teachers (12h each).
                new SubjectSpec("MATH", "Mathematics", "4.0", 6, null, 10, 6),
                // 20 classes x 4h = 80h; at 16h/week a teacher covers 4 classes -> 5 teachers (16h each).
                new SubjectSpec("PHY", "Physics", "3.0", 4, "lab", 5, 5),
                new SubjectSpec("TECH", "Technology", "2.5", 4, "computer_room", 5, 5),
                new SubjectSpec("ANG", "English", "2.0", 4, null, 5, 5),
                new SubjectSpec("HIST", "History", "1.5", 4, null, 5, 5),
                new SubjectSpec("ARTS", "Arts", "1.5", 4, null, 5, 5),
                // 20 classes x 2h = 40h; at 16h/week 3 teachers suffice (14, 14 and 12 periods).
                new SubjectSpec("SPORT", "Sport", "1.0", 2, null, 3, 5)
        );
        return build(
                "Fictional P0-2 heavy-load 20-class scenario (28 periods per class, Sport 2h)",
                "Fictional experiment data only; not official school data or rules. 20 classes x 28 hours (Sport 2h, no padding), 38 shared teachers staffed within the 16-period weekly hard limit, limited shared labs and computer rooms, teacher unavailability.",
                subjects,
                20,
                3,
                3,
                2,
                new SolverSettings(10, 6, 4, 3, SolverSettings.DEFAULT_WEEKLY_HOURS_LIMIT, HEAVY_THRESHOLD, 120)
        );
    }

    /**
     * Deliberately impossible 2-class scenario: teacher T-MATH-1 has 8 assigned
     * MATH periods but a fictional daily limit of 1, so at most 5 can be placed
     * across the 5 teaching days. All unplaced lessons should report DAILY_LIMIT.
     */
    public static TimetableSolution impossibleDailyLimit() {
        List<SubjectSpec> subjects = List.of(
                new SubjectSpec("MATH", "Mathematics", "3.0", 4, null, 1, 1),
                new SubjectSpec("PHY", "Physics", "2.0", 2, "lab", 1, null),
                new SubjectSpec("TECH", "Technology", "1.0", 2, "computer_room", 1, 3),
                new SubjectSpec("ANG", "English", "1.0", 2, null, 1, null)
        );
        return build(
                "Fictional P0-2 deliberately impossible scenario (teacher daily limit)",
                "Fictional experiment data only. Teacher T-MATH-1 has 8 weekly MATH periods, a daily limit of 1, and only 5 teaching days: at least 3 MATH occurrences cannot be placed without violating H-08.",
                subjects,
                2,
                1,
                1,
                2,
                new SolverSettings(10, 6, 4, 3, SolverSettings.DEFAULT_WEEKLY_HOURS_LIMIT, HEAVY_THRESHOLD, 120)
        );
    }

    private static TimetableSolution build(
            String scenario,
            String note,
            List<SubjectSpec> subjectSpecs,
            int classCount,
            int labCount,
            int computerRoomCount,
            int unavailablePerTeacher,
            SolverSettings settings
    ) {
        List<TimeSlot> timeSlots = timeSlots();
        List<TimeSlot> enabledSlots = timeSlots.stream().filter(TimeSlot::enabled).toList();

        List<Room> rooms = new ArrayList<>();
        List<Room> homeRooms = new ArrayList<>();
        for (int i = 1; i <= classCount; i++) {
            Room home = new Room("HR" + i, "Home Room " + i, 36, "classroom");
            rooms.add(home);
            homeRooms.add(home);
        }
        List<Room> labs = new ArrayList<>();
        for (int i = 1; i <= labCount; i++) {
            Room lab = new Room("LAB" + i, "Lab " + i, 24, "lab");
            rooms.add(lab);
            labs.add(lab);
        }
        List<Room> computerRooms = new ArrayList<>();
        for (int i = 1; i <= computerRoomCount; i++) {
            Room room = new Room("INFO" + i, "Computer Room " + i, 30, "computer_room");
            rooms.add(room);
            computerRooms.add(room);
        }

        List<SchoolClass> classes = new ArrayList<>();
        for (int i = 1; i <= classCount; i++) {
            classes.add(new SchoolClass(
                    "C" + i,
                    "Fictional Class " + i,
                    "1AS",
                    "TC_ST",
                    homeRooms.get(i - 1),
                    36
            ));
        }

        List<Subject> subjects = new ArrayList<>();
        List<Teacher> teachers = new ArrayList<>();
        List<TeacherUnavailability> unavailabilities = new ArrayList<>();
        List<TeachingAssignment> assignments = new ArrayList<>();
        List<Lesson> lessons = new ArrayList<>();

        int globalTeacherIndex = 0;
        for (SubjectSpec spec : subjectSpecs) {
            Subject subject = new Subject("SUB-" + spec.code, spec.code, spec.name);
            subjects.add(subject);

            List<Teacher> subjectTeachers = new ArrayList<>();
            for (int n = 1; n <= spec.teacherCount; n++) {
                Teacher teacher = new Teacher(
                        "T-" + spec.code + "-" + n,
                        "Fictional Teacher " + spec.code + "-" + n,
                        "t-" + spec.code.toLowerCase() + "-" + n + "@example.test",
                        spec.code,
                        spec.dailyMaxHours,
                        null
                );
                subjectTeachers.add(teacher);
                teachers.add(teacher);
                for (int u = 0; u < unavailablePerTeacher; u++) {
                    int slotIndex = (globalTeacherIndex * 5 + u * 11 + 3) % enabledSlots.size();
                    // Make the second unavailable slot distinct from the first.
                    if (u > 0) {
                        while (slotIndex == (globalTeacherIndex * 5 + 3) % enabledSlots.size()) {
                            slotIndex = (slotIndex + 1) % enabledSlots.size();
                        }
                    }
                    unavailabilities.add(new TeacherUnavailability(teacher, enabledSlots.get(slotIndex)));
                }
                globalTeacherIndex++;
            }

            for (int classIndex = 0; classIndex < classes.size(); classIndex++) {
                SchoolClass schoolClass = classes.get(classIndex);
                Teacher teacher = subjectTeachers.get(classIndex % subjectTeachers.size());
                assignments.add(new TeachingAssignment(schoolClass, subject, teacher));
                for (int occurrence = 1; occurrence <= spec.weeklyHours; occurrence++) {
                    lessons.add(new Lesson(
                            schoolClass.id() + "-" + spec.code + "-" + occurrence,
                            schoolClass,
                            subject,
                            teacher,
                            new BigDecimal(spec.coefficient),
                            occurrence,
                            spec.requiredRoomType
                    ));
                }
            }
        }

        return new TimetableSolution(
                scenario,
                note,
                ACADEMIC_YEAR,
                rooms,
                timeSlots,
                subjects,
                teachers,
                unavailabilities,
                classes,
                assignments,
                settings,
                lessons
        );
    }

    private static List<TimeSlot> timeSlots() {
        List<TimeSlot> slots = new ArrayList<>();
        for (int day = 1; day <= 5; day++) {
            for (int period = 1; period <= 7; period++) {
                int index = (day - 1) * 7 + period;
                boolean enabled = index != 35;
                String start;
                String end;
                if (period == 1) {
                    start = "08:00";
                    end = "09:00";
                } else if (period == 2) {
                    start = "09:00";
                    end = "09:55";
                } else if (period == 3) {
                    start = "10:05";
                    end = "11:00";
                } else if (period == 4) {
                    start = "11:00";
                    end = "12:00";
                } else if (period == 5) {
                    start = "13:00";
                    end = "14:00";
                } else if (period == 6) {
                    start = "14:00";
                    end = "15:00";
                } else {
                    start = "15:00";
                    end = "16:00";
                }
                slots.add(new TimeSlot("TS" + index, day, period, start, end, enabled));
            }
        }
        return slots;
    }

    private record SubjectSpec(
            String code,
            String name,
            String coefficient,
            int weeklyHours,
            String requiredRoomType,
            int teacherCount,
            Integer dailyMaxHours
    ) {
    }
}
