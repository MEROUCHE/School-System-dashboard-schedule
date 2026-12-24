package com.smug.solverprototype.support;

import ai.timefold.solver.core.api.score.HardMediumSoftScore;
import ai.timefold.solver.core.api.solver.SolutionManager;
import ai.timefold.solver.core.api.solver.SolverFactory;
import com.smug.solverprototype.dataset.DatasetLoader;
import com.smug.solverprototype.domain.Lesson;
import com.smug.solverprototype.domain.Placement;
import com.smug.solverprototype.domain.Room;
import com.smug.solverprototype.domain.TimeSlot;
import com.smug.solverprototype.domain.TimetableSolution;
import com.smug.solverprototype.solver.SolverRunner;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Shared deterministic mutations for P0-2 test fixtures. Mutates only the
 * in-memory prototype solution; no file or database is touched.
 */
public final class TestFixtures {

    private TestFixtures() {
    }

    public static TimetableSolution dataset() {
        return DatasetLoader.loadFromClasspath("/dataset.json");
    }

    /** Loads dataset.json with one exact text replacement, for settings/override tests. */
    public static TimetableSolution datasetWith(String search, String replacement) {
        try (InputStream in = TestFixtures.class.getResourceAsStream("/dataset.json")) {
            assertNotNull(in, "Dataset resource missing");
            String json = new String(in.readAllBytes(), StandardCharsets.UTF_8)
                    .replace("\r\n", "\n")
                    .replace('\r', '\n');
            if (!json.contains(search)) {
                throw new AssertionError("Dataset JSON does not contain fixture text: " + search);
            }
            return DatasetLoader.parseJson(json.replace(search, replacement));
        } catch (IOException e) {
            throw new IllegalStateException("Could not read /dataset.json", e);
        }
    }

    public static Lesson lesson(TimetableSolution solution, String lessonId) {
        return solution.getLessons().stream()
                .filter(lesson -> lesson.getId().equals(lessonId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing lesson " + lessonId));
    }

    public static TimeSlot slot(TimetableSolution solution, String slotId) {
        return solution.getTimeSlots().stream()
                .filter(slot -> slot.id().equals(slotId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing time slot " + slotId));
    }

    public static Room room(TimetableSolution solution, String roomId) {
        return solution.getRooms().stream()
                .filter(room -> room.id().equals(roomId))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Missing room " + roomId));
    }

    public static void place(TimetableSolution solution, String lessonId, String slotId, String roomId) {
        lesson(solution, lessonId).placeAt(slot(solution, slotId), room(solution, roomId));
    }

    public static void lock(TimetableSolution solution, String lessonId, String slotId, String roomId) {
        lesson(solution, lessonId).lockAt(slot(solution, slotId), room(solution, roomId));
    }

    public static void partialSlotOnly(TimetableSolution solution, String lessonId, String slotId) {
        lesson(solution, lessonId).setPlacement(new Placement(slot(solution, slotId), null));
    }

    public static void partialRoomOnly(TimetableSolution solution, String lessonId, String roomId) {
        lesson(solution, lessonId).setPlacement(new Placement(null, room(solution, roomId)));
    }

    /**
     * Replaces the solution's slot facts with copies where only the named slot
     * ids stay enabled. Existing placements still point at old TimeSlot records
     * with the same ids, so callers that re-place lessons should use {@link #slot}
     * after this call.
     */
    public static void enableOnly(TimetableSolution solution, String... enabledSlotIds) {
        Set<String> enabled = new HashSet<>(List.of(enabledSlotIds));
        List<TimeSlot> copies = new ArrayList<>();
        for (TimeSlot slot : solution.getTimeSlots()) {
            copies.add(new TimeSlot(
                    slot.id(),
                    slot.dayNo(),
                    slot.periodNo(),
                    slot.startTime(),
                    slot.endTime(),
                    enabled.contains(slot.id())
            ));
        }
        solution.getTimeSlots().clear();
        solution.getTimeSlots().addAll(copies);
    }

    /**
     * Recomputes the score through Timefold's constraint streams without
     * running local search, for comparison with the independent evaluator.
     */
    public static HardMediumSoftScore timefoldScore(TimetableSolution solution) {
        SolverFactory<TimetableSolution> factory =
                SolverRunner.buildSolverFactory(Duration.ofSeconds(1), 0L);
        SolutionManager<TimetableSolution, HardMediumSoftScore> manager = SolutionManager.create(factory);
        HardMediumSoftScore score = manager.update(solution);
        assertNotNull(score, "Timefold must return a score");
        return score;
    }
}
