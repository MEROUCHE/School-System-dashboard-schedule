package com.smug.solverprototype.validation;

import com.smug.solverprototype.domain.Lesson;
import com.smug.solverprototype.domain.Room;
import com.smug.solverprototype.domain.Teacher;
import com.smug.solverprototype.domain.TeacherUnavailability;
import com.smug.solverprototype.domain.TimeSlot;
import com.smug.solverprototype.domain.TimetableSolution;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Explains every unplaced lesson with a stable Section 7.3.5 category and
 * deterministic context. The analysis uses counterfactual relaxations against
 * the final partial placement:
 * <ul>
 *   <li>if relaxing locked occupancy makes the lesson placeable: LOCKED_CONFLICT;</li>
 *   <li>else if relaxing the teacher daily limit makes it placeable: DAILY_LIMIT;</li>
 *   <li>else each of teacher unavailability, required room availability and
 *       class slot availability is relaxed separately. If exactly one explains
 *       the blockage, its category is returned. If none or several single
 *       factors are needed, the combined blockage is NO_COMMON_SLOT.</li>
 * </ul>
 * The rule is deterministic and does not read Timefold's score.
 */
public final class UnplacedReasonAnalyzer {

    private UnplacedReasonAnalyzer() {
    }

    public record UnplacedLessonReason(
            String lessonId,
            String classId,
            String subjectCode,
            String teacherId,
            UnplacedReasonCode code,
            String context
    ) {
    }

    private enum Relaxation {
        LOCKS,
        DAILY_LIMIT,
        UNAVAILABILITY,
        ROOM_OCCUPANCY,
        CLASS_OCCUPANCY
    }

    public static List<UnplacedLessonReason> analyze(TimetableSolution solution) {
        List<TimeSlot> enabledSlots = solution.getTimeSlots().stream()
                .filter(TimeSlot::enabled)
                .sorted(Comparator.comparingInt(TimeSlot::dayNo)
                        .thenComparingInt(TimeSlot::periodNo)
                        .thenComparing(TimeSlot::id))
                .toList();
        List<Room> roomsSorted = solution.getRooms().stream()
                .sorted(Comparator.comparing(Room::id))
                .toList();

        Set<String> unavailable = new HashSet<>();
        for (TeacherUnavailability row : solution.getTeacherUnavailabilities()) {
            unavailable.add(key(row.teacher().id(), row.timeSlot().id()));
        }

        List<Lesson> placed = solution.getLessons().stream()
                .filter(Lesson::isPlaced)
                .sorted(Comparator.comparing(Lesson::getId))
                .toList();
        PlacementIndex index = new PlacementIndex(placed);

        List<UnplacedLessonReason> reasons = new ArrayList<>();
        List<Lesson> unplaced = solution.getLessons().stream()
                .filter(lesson -> !lesson.isPlaced())
                .sorted(Comparator.comparing(Lesson::getId))
                .toList();
        for (Lesson lesson : unplaced) {
            List<Room> validRooms = validRooms(lesson, roomsSorted);
            UnplacedReasonCode code = classify(lesson, validRooms, enabledSlots, unavailable, index);
            String context = context(lesson, validRooms, enabledSlots, unavailable, index);
            reasons.add(new UnplacedLessonReason(
                    lesson.getId(),
                    lesson.getSchoolClass().id(),
                    lesson.getSubject().code(),
                    lesson.getTeacher().id(),
                    code,
                    context
            ));
        }
        return List.copyOf(reasons);
    }

    private static UnplacedReasonCode classify(
            Lesson lesson,
            List<Room> validRooms,
            List<TimeSlot> enabledSlots,
            Set<String> unavailable,
            PlacementIndex index
    ) {
        if (validRooms.isEmpty()) {
            return UnplacedReasonCode.ROOM_TYPE_UNAVAILABLE;
        }
        if (canPlace(lesson, validRooms, enabledSlots, unavailable, index, Set.of())) {
            // The final partial placement still has a legal position. This is a
            // search-quality fallback, not a structural unavailability.
            return UnplacedReasonCode.NO_COMMON_SLOT;
        }
        if (canPlace(lesson, validRooms, enabledSlots, unavailable, index, Set.of(Relaxation.LOCKS))) {
            return UnplacedReasonCode.LOCKED_CONFLICT;
        }
        if (canPlace(lesson, validRooms, enabledSlots, unavailable, index, Set.of(Relaxation.DAILY_LIMIT))) {
            return UnplacedReasonCode.DAILY_LIMIT;
        }

        boolean unavailabilityExplains = canPlace(
                lesson, validRooms, enabledSlots, unavailable, index, Set.of(Relaxation.UNAVAILABILITY));
        boolean roomExplains = lesson.getRequiredRoomType() != null && canPlace(
                lesson, validRooms, enabledSlots, unavailable, index, Set.of(Relaxation.ROOM_OCCUPANCY));
        boolean classExplains = canPlace(
                lesson, validRooms, enabledSlots, unavailable, index, Set.of(Relaxation.CLASS_OCCUPANCY));

        if (unavailabilityExplains && !roomExplains && !classExplains) {
            return UnplacedReasonCode.TEACHER_UNAVAILABLE;
        }
        if (roomExplains && !unavailabilityExplains && !classExplains) {
            return UnplacedReasonCode.ROOM_TYPE_UNAVAILABLE;
        }
        if (classExplains && !unavailabilityExplains && !roomExplains) {
            return UnplacedReasonCode.CLASS_SLOT_SHORTAGE;
        }
        return UnplacedReasonCode.NO_COMMON_SLOT;
    }

    private static boolean canPlace(
            Lesson lesson,
            List<Room> validRooms,
            List<TimeSlot> enabledSlots,
            Set<String> unavailable,
            PlacementIndex index,
            Set<Relaxation> relaxations
    ) {
        boolean relaxLocks = relaxations.contains(Relaxation.LOCKS);
        boolean relaxDaily = relaxations.contains(Relaxation.DAILY_LIMIT);
        boolean relaxUnavailability = relaxations.contains(Relaxation.UNAVAILABILITY);
        boolean relaxRoom = relaxations.contains(Relaxation.ROOM_OCCUPANCY);
        boolean relaxClass = relaxations.contains(Relaxation.CLASS_OCCUPANCY);

        Teacher teacher = lesson.getTeacher();
        for (TimeSlot slot : enabledSlots) {
            if (!relaxUnavailability && unavailable.contains(key(teacher.id(), slot.id()))) {
                continue;
            }
            if (!relaxDaily && teacher.dailyMaxHours() != null) {
                int already = index.teacherDayCount(teacher.id(), slot.dayNo(), relaxLocks);
                if (already + 1 > teacher.dailyMaxHours()) {
                    continue;
                }
            }
            for (Room room : validRooms) {
                if (!relaxClass && index.classOccupied(lesson.getSchoolClass().id(), slot.id(), relaxLocks)) {
                    continue;
                }
                if (index.teacherOccupied(teacher.id(), slot.id(), relaxLocks)) {
                    continue;
                }
                if (!relaxRoom) {
                    List<Lesson> roomOccupants = index.roomOccupants(room.id(), slot.id(), relaxLocks);
                    if (!roomOccupants.isEmpty()) {
                        boolean onlyOwnClassHomeRoomConflict = relaxClass
                                && lesson.getRequiredRoomType() == null
                                && roomOccupants.stream().allMatch(occupant ->
                                occupant.getSchoolClass().id().equals(lesson.getSchoolClass().id()));
                        if (!onlyOwnClassHomeRoomConflict) {
                            continue;
                        }
                    }
                }
                return true;
            }
        }
        return false;
    }

    private static List<Room> validRooms(Lesson lesson, List<Room> roomsSorted) {
        if (lesson.getRequiredRoomType() != null) {
            return roomsSorted.stream()
                    .filter(room -> room.roomType().equals(lesson.getRequiredRoomType()))
                    .toList();
        }
        return List.of(lesson.getHomeRoom());
    }

    private static String context(
            Lesson lesson,
            List<Room> validRooms,
            List<TimeSlot> enabledSlots,
            Set<String> unavailable,
            PlacementIndex index
    ) {
        Teacher teacher = lesson.getTeacher();
        long unavailableEnabled = enabledSlots.stream()
                .filter(slot -> unavailable.contains(key(teacher.id(), slot.id())))
                .count();
        long daysAtLimit = 0;
        if (teacher.dailyMaxHours() != null) {
            int[] teachingDays = enabledSlots.stream()
                    .mapToInt(TimeSlot::dayNo)
                    .distinct()
                    .sorted()
                    .toArray();
            for (int day : teachingDays) {
                if (index.teacherDayCount(teacher.id(), day, false) >= teacher.dailyMaxHours()) {
                    daysAtLimit++;
                }
            }
        }
        long lockedPlaced = index.placed.stream().filter(Lesson::isLocked).count();
        String roomContext = lesson.getRequiredRoomType() == null
                ? "homeRoom=" + lesson.getHomeRoom().id()
                : "requiredRoomType=" + lesson.getRequiredRoomType() + ",matchingRooms=" + validRooms.size();
        return "teacher=" + teacher.id()
                + ", enabledSlots=" + enabledSlots.size()
                + ", teacherUnavailableEnabledSlots=" + unavailableEnabled
                + ", teacherDailyMax=" + (teacher.dailyMaxHours() == null ? "none" : teacher.dailyMaxHours())
                + ", teacherDaysAtDailyLimit=" + daysAtLimit
                + ", " + roomContext
                + ", lockedPlacedLessons=" + lockedPlaced
                + ", classPlacedLessons=" + index.classPlacedCount(lesson.getSchoolClass().id())
                + ", teacherPlacedLessons=" + index.teacherPlacedCount(teacher.id());
    }

    private static String key(String left, String right) {
        return left + "\u0000" + right;
    }

    private static final class PlacementIndex {
        private final List<Lesson> placed;
        private final Map<String, Map<String, List<Lesson>>> classSlot = new HashMap<>();
        private final Map<String, Map<String, List<Lesson>>> teacherSlot = new HashMap<>();
        private final Map<String, Map<String, List<Lesson>>> roomSlot = new HashMap<>();
        private final Map<String, Map<Integer, Integer>> teacherDayUnlocked = new HashMap<>();
        private final Map<String, Map<Integer, Integer>> teacherDayAll = new HashMap<>();
        private final Map<String, Integer> classCount = new HashMap<>();
        private final Map<String, Integer> teacherCount = new HashMap<>();

        private PlacementIndex(List<Lesson> placed) {
            this.placed = placed;
            for (Lesson lesson : placed) {
                String slotId = lesson.getTimeSlot().id();
                String classId = lesson.getSchoolClass().id();
                String teacherId = lesson.getTeacher().id();
                String roomId = lesson.getRoom().id();
                classSlot.computeIfAbsent(classId, ignored -> new HashMap<>())
                        .computeIfAbsent(slotId, ignored -> new ArrayList<>()).add(lesson);
                teacherSlot.computeIfAbsent(teacherId, ignored -> new HashMap<>())
                        .computeIfAbsent(slotId, ignored -> new ArrayList<>()).add(lesson);
                roomSlot.computeIfAbsent(roomId, ignored -> new HashMap<>())
                        .computeIfAbsent(slotId, ignored -> new ArrayList<>()).add(lesson);
                int dayNo = lesson.getTimeSlot().dayNo();
                teacherDayAll.computeIfAbsent(teacherId, ignored -> new HashMap<>())
                        .merge(dayNo, 1, Integer::sum);
                if (!lesson.isLocked()) {
                    teacherDayUnlocked.computeIfAbsent(teacherId, ignored -> new HashMap<>())
                            .merge(dayNo, 1, Integer::sum);
                }
                classCount.merge(classId, 1, Integer::sum);
                teacherCount.merge(teacherId, 1, Integer::sum);
            }
        }

        private List<Lesson> occupants(Map<String, Map<String, List<Lesson>>> map,
                                       String resourceId,
                                       String slotId,
                                       boolean skipLocked) {
            List<Lesson> list = map.getOrDefault(resourceId, Map.of()).get(slotId);
            if (list == null || list.isEmpty()) {
                return List.of();
            }
            if (!skipLocked) {
                return list;
            }
            return list.stream().filter(lesson -> !lesson.isLocked()).toList();
        }

        private boolean classOccupied(String classId, String slotId, boolean skipLocked) {
            return !occupants(classSlot, classId, slotId, skipLocked).isEmpty();
        }

        private boolean teacherOccupied(String teacherId, String slotId, boolean skipLocked) {
            return !occupants(teacherSlot, teacherId, slotId, skipLocked).isEmpty();
        }

        private List<Lesson> roomOccupants(String roomId, String slotId, boolean skipLocked) {
            return occupants(roomSlot, roomId, slotId, skipLocked);
        }

        private int teacherDayCount(String teacherId, int dayNo, boolean skipLocked) {
            Map<String, Map<Integer, Integer>> source = skipLocked ? teacherDayUnlocked : teacherDayAll;
            return source.getOrDefault(teacherId, Map.of()).getOrDefault(dayNo, 0);
        }

        private int classPlacedCount(String classId) {
            return classCount.getOrDefault(classId, 0);
        }

        private int teacherPlacedCount(String teacherId) {
            return teacherCount.getOrDefault(teacherId, 0);
        }
    }
}
