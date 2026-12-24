package com.smug.solverprototype.validation;

import com.smug.solverprototype.dataset.FictionalDatasets;
import com.smug.solverprototype.domain.TeacherUnavailability;
import com.smug.solverprototype.domain.TimetableSolution;
import com.smug.solverprototype.support.TestFixtures;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UnplacedReasonAnalyzerTest {

    @Test
    void roomTypeUnavailableWhenNoMatchingRoomExists() {
        TimetableSolution solution = TestFixtures.dataset();
        solution.getRooms().removeIf(room -> room.roomType().equals("lab"));

        UnplacedReasonAnalyzer.UnplacedLessonReason reason = reasonFor(solution, "C1-PHY-1");

        assertEquals(UnplacedReasonCode.ROOM_TYPE_UNAVAILABLE, reason.code());
        assertTrue(reason.context().contains("requiredRoomType=lab"));
        assertTrue(reason.context().contains("matchingRooms=0"));
    }

    @Test
    void roomTypeUnavailableWhenAllMatchingRoomsAreOccupied() {
        TimetableSolution solution = FictionalDatasets.fourClass();
        TestFixtures.enableOnly(solution, "TS1");
        // C2-PHY-1 uses the only lab at TS1 with a different teacher and class.
        TestFixtures.place(solution, "C2-PHY-1", "TS1", "LAB1");

        UnplacedReasonAnalyzer.UnplacedLessonReason reason = reasonFor(solution, "C1-PHY-1");

        assertEquals(UnplacedReasonCode.ROOM_TYPE_UNAVAILABLE, reason.code());
        assertTrue(reason.context().contains("matchingRooms=1"));
        assertTrue(reason.context().contains("enabledSlots=1"));
    }

    @Test
    void lockedConflictWhenLockedLessonsOccupyAllClassSlots() {
        TimetableSolution solution = TestFixtures.dataset();
        TestFixtures.enableOnly(solution, "TS1", "TS2");
        TestFixtures.lock(solution, "C1-MATH-1", "TS1", "R1");
        TestFixtures.lock(solution, "C1-MATH-2", "TS2", "R1");

        UnplacedReasonAnalyzer.UnplacedLessonReason reason = reasonFor(solution, "C1-MATH-3");

        assertEquals(UnplacedReasonCode.LOCKED_CONFLICT, reason.code());
        assertTrue(reason.context().contains("lockedPlacedLessons=2"));
        assertTrue(reason.context().contains("classPlacedLessons=2"));
    }

    @Test
    void dailyLimitWhenTeacherIsAtLimitEveryTeachingDay() {
        TimetableSolution solution = FictionalDatasets.impossibleDailyLimit();
        // Place 5 of T-MATH-1's 8 MATH periods, one per day at P2.
        TestFixtures.place(solution, "C1-MATH-1", "TS2", "HR1");
        TestFixtures.place(solution, "C1-MATH-2", "TS9", "HR1");
        TestFixtures.place(solution, "C1-MATH-3", "TS16", "HR1");
        TestFixtures.place(solution, "C1-MATH-4", "TS23", "HR1");
        TestFixtures.place(solution, "C2-MATH-1", "TS30", "HR2");

        List<UnplacedReasonAnalyzer.UnplacedLessonReason> reasons =
                UnplacedReasonAnalyzer.analyze(solution);
        List<UnplacedReasonAnalyzer.UnplacedLessonReason> repeated =
                UnplacedReasonAnalyzer.analyze(solution);

        assertEquals(reasons, repeated, "Reason analysis must be deterministic");
        assertEquals(
                reasons.stream().map(UnplacedReasonAnalyzer.UnplacedLessonReason::lessonId).sorted().toList(),
                reasons.stream().map(UnplacedReasonAnalyzer.UnplacedLessonReason::lessonId).toList(),
                "Reasons must be sorted by lesson id"
        );
        Map<String, UnplacedReasonAnalyzer.UnplacedLessonReason> byId = reasons.stream()
                .collect(Collectors.toMap(UnplacedReasonAnalyzer.UnplacedLessonReason::lessonId,
                        Function.identity()));
        for (String lessonId : List.of("C2-MATH-2", "C2-MATH-3", "C2-MATH-4")) {
            UnplacedReasonAnalyzer.UnplacedLessonReason reason = byId.get(lessonId);
            assertEquals(UnplacedReasonCode.DAILY_LIMIT, reason.code(), lessonId);
            assertTrue(reason.context().contains("teacher=T-MATH-1"), lessonId);
            assertTrue(reason.context().contains("teacherDailyMax=1"), lessonId);
            assertTrue(reason.context().contains("teacherDaysAtDailyLimit=5"), lessonId);
        }
        assertEquals(UnplacedReasonCode.NO_COMMON_SLOT, byId.get("C1-PHY-1").code(),
                "A still-placeable unplaced lesson is a search-quality fallback");
    }

    @Test
    void teacherUnavailableWhenAllEnabledSlotsAreUnavailable() {
        TimetableSolution solution = TestFixtures.dataset();
        TestFixtures.enableOnly(solution, "TS1");
        var lesson = TestFixtures.lesson(solution, "C1-MATH-1");
        solution.getTeacherUnavailabilities().add(new TeacherUnavailability(
                lesson.getTeacher(), TestFixtures.slot(solution, "TS1")));

        UnplacedReasonAnalyzer.UnplacedLessonReason reason = reasonFor(solution, "C1-MATH-1");

        assertEquals(UnplacedReasonCode.TEACHER_UNAVAILABLE, reason.code());
        assertTrue(reason.context().contains("enabledSlots=1"));
        assertTrue(reason.context().contains("teacherUnavailableEnabledSlots=1"));
    }

    @Test
    void classSlotShortageWhenClassHasNoFreeEnabledSlot() {
        TimetableSolution solution = TestFixtures.dataset();
        TestFixtures.enableOnly(solution, "TS1", "TS2");
        // Two different teachers occupy C1's two enabled slots; T1 is still free.
        TestFixtures.place(solution, "C1-PHY-1", "TS1", "R2");
        TestFixtures.place(solution, "C1-ANG-1", "TS2", "R1");

        UnplacedReasonAnalyzer.UnplacedLessonReason reason = reasonFor(solution, "C1-MATH-3");

        assertEquals(UnplacedReasonCode.CLASS_SLOT_SHORTAGE, reason.code());
        assertTrue(reason.context().contains("classPlacedLessons=2"));
        assertTrue(reason.context().contains("teacherPlacedLessons=0"));
    }

    @Test
    void noCommonSlotWhenClassAndTeacherBlockEveryEnabledSlot() {
        TimetableSolution solution = TestFixtures.dataset();
        TestFixtures.enableOnly(solution, "TS1", "TS2");
        // TS1 and TS2 are each blocked by both C1 class occupancy and T1 occupancy.
        TestFixtures.place(solution, "C1-PHY-1", "TS1", "R2");
        TestFixtures.place(solution, "C1-ANG-1", "TS2", "R1");
        TestFixtures.place(solution, "C2-MATH-1", "TS1", "R3");
        TestFixtures.place(solution, "C2-MATH-2", "TS2", "R3");

        UnplacedReasonAnalyzer.UnplacedLessonReason reason = reasonFor(solution, "C1-MATH-3");

        assertEquals(UnplacedReasonCode.NO_COMMON_SLOT, reason.code());
        assertTrue(reason.context().contains("classPlacedLessons=2"));
        assertTrue(reason.context().contains("teacherPlacedLessons=2"));
    }

    @Test
    void noCommonSlotFallbackWhenFinalPartialSolutionStillHasLegalPosition() {
        TimetableSolution solution = TestFixtures.dataset();

        UnplacedReasonAnalyzer.UnplacedLessonReason reason = reasonFor(solution, "C1-MATH-1");

        assertEquals(UnplacedReasonCode.NO_COMMON_SLOT, reason.code());
        assertTrue(reason.context().contains("teacherPlacedLessons=0"));
        assertEquals("C1", reason.classId());
        assertEquals("MATH", reason.subjectCode());
        assertEquals("T1", reason.teacherId());
    }

    private static UnplacedReasonAnalyzer.UnplacedLessonReason reasonFor(
            TimetableSolution solution,
            String lessonId
    ) {
        return UnplacedReasonAnalyzer.analyze(solution).stream()
                .filter(reason -> reason.lessonId().equals(lessonId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing unplaced reason for " + lessonId));
    }
}
