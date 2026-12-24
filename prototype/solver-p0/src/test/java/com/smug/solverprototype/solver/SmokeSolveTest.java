package com.smug.solverprototype.solver;

import com.smug.solverprototype.VersionInfo;
import com.smug.solverprototype.dataset.DatasetLoader;
import com.smug.solverprototype.domain.Lesson;
import com.smug.solverprototype.domain.TimetableSolution;
import com.smug.solverprototype.output.GridPrinter;
import com.smug.solverprototype.scoring.ScoreEvaluator;
import com.smug.solverprototype.validation.UnplacedReasonAnalyzer;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SmokeSolveTest {

    @Test
    void timefoldBootsAndFillsBothPlanningVariablesForTheFictionalDataset() {
        TimetableSolution problem = DatasetLoader.loadFromClasspath("/dataset.json");
        assertTrue(problem.getLessons().stream().allMatch(lesson -> !lesson.isPlaced()));

        SolverRunner.SolveResult result = SolverRunner.solve(problem, Duration.ofSeconds(1));
        TimetableSolution solution = result.solution();
        ScoreEvaluator.ScoreReport report = ScoreEvaluator.evaluate(solution);

        assertNotNull(solution);
        assertEquals(20, solution.getLessons().size());
        assertEquals(0, solution.getScore().hardScore());
        assertEquals(0, solution.getScore().mediumScore());
        assertTrue(solution.getScore().softScore() < 0, "Real soft rules should penalise the solved draft");
        assertEquals(solution.getScore(), report.totalScore());
        assertTrue(report.hardValid());
        assertTrue(report.complete());
        assertEquals(20, solution.getLessons().stream().filter(Lesson::isPlaced).count());
        assertTrue(solution.getLessons().stream().allMatch(lesson -> lesson.getTimeSlot() != null));
        assertTrue(solution.getLessons().stream().allMatch(lesson -> lesson.getRoom() != null));
        assertTrue(solution.getLessons().stream().allMatch(lesson -> lesson.getTimeSlot().enabled()));
        assertTrue(UnplacedReasonAnalyzer.analyze(solution).isEmpty());
        assertFalse(result.elapsed().isNegative());
        assertTrue(result.elapsed().toSeconds() >= 1, "The solver should honour the one-second smoke budget");
    }

    @Test
    void gridOutputShowsBothClassGridsAfterTheSmokeSolve() {
        TimetableSolution problem = DatasetLoader.loadFromClasspath("/dataset.json");
        SolverRunner.SolveResult result = SolverRunner.solve(problem, Duration.ofMillis(300));

        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try (PrintStream out = new PrintStream(buffer, true, StandardCharsets.UTF_8)) {
            GridPrinter.printTimetableGrids(result.solution(), out);
        }
        String output = buffer.toString(StandardCharsets.UTF_8);

        assertTrue(output.contains("Class C1 - 1AS ST 1"));
        assertTrue(output.contains("Class C2 - 1AS ST 2"));
        assertTrue(output.contains("Sunday"));
        assertTrue(output.contains("Thursday"));
        assertTrue(output.contains("P7"));
        assertEquals(2, output.split("Unplaced: none", -1).length - 1,
                "Each class grid should report that all lessons are fully placed");
    }

    @Test
    void artifactVersionsAreResolvedFromTheBuild() {
        assertFalse(VersionInfo.prototypeVersion().equals("unknown"));
        assertFalse(VersionInfo.timefoldVersion().equals("unknown"));
    }
}
